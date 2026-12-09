package com.ericsson.leaving.api.services.listeners;

import java.io.IOException;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import com.ericsson.leaving.api.config.NatsProperties;
import com.ericsson.leaving.api.models.MailPayload;
import com.ericsson.leaving.api.services.RetireItemService;
import com.ericsson.leaving.api.services.utils.GraphUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.nats.client.*;
import io.nats.client.api.AckPolicy;
import io.nats.client.api.ConsumerConfiguration;
import io.nats.client.api.DeliverPolicy;

@Component
public class EmailNatsListener implements SmartLifecycle {
    private final Logger logger = LoggerFactory.getLogger(EmailNatsListener.class);
    private final ObjectMapper mapper = new ObjectMapper();

    private final Connection connection;
    private final JetStreamManagement jsm;
    private final RetireItemService retireService;
    private final GraphUtil graphUtil;
    private final NatsProperties props;

    private Dispatcher dispatcher;
    private JetStreamSubscription subscription;
    private volatile boolean running;

    public EmailNatsListener(Connection connection, JetStreamManagement jsm,
                             RetireItemService retireService,
                             GraphUtil graphUtil, NatsProperties props) {
        this.connection = connection;
        this.jsm = jsm;
        this.retireService = retireService;
        this.graphUtil = graphUtil;
        this.props = props;
    }

    @Override
    public void start() {
        try {
            // The durable push consumer. Passing the configuration to PushSubscribeOptions is what
            // creates it — js.subscribe fills in the dispatcher's deliver subject itself. Explicit
            // ack policy = WE decide when a message is done.
            ConsumerConfiguration consumerConfig = ConsumerConfiguration.builder()
                .durable(props.getConsumer())
                .filterSubject(props.getSubject())
                .ackPolicy(AckPolicy.Explicit)
                .ackWait(Duration.ofSeconds(props.getAckWaitSeconds()))
                .maxDeliver(props.getMaxDeliver())
                .deliverPolicy(DeliverPolicy.All)
                .build();

            // Dispatcher-based push subscription — the handler is invoked
            // on the dispatcher thread for every message; no polling needed.
            JetStream js = connection.jetStream();
            dispatcher = connection.createDispatcher();

            PushSubscribeOptions subscribeOptions = PushSubscribeOptions.builder()
                .stream(props.getStream())
                .configuration(consumerConfig)
                .build();

            // When a MessageHandler is supplied, auto-ack is off — acking is
            // fully under our control. (On jnats < 2.17 this method has an
            // extra `boolean autoAck` parameter — pass false.)
            try {
                subscription = subscribe(js, subscribeOptions);
            } catch (IllegalArgumentException e) {
                if (!isStaleConsumer(e)) {
                    throw e;
                }
                logger.warn("Stored consumer '{}' cannot serve this configuration ({}); recreating it.",
                            props.getConsumer(), e.getMessage());
                jsm.deleteConsumer(props.getStream(), props.getConsumer());
                subscription = subscribe(js, subscribeOptions);
            }

            running = true;
            logger.info("Subscribed to '{}' as durable consumer '{}'",
                        props.getSubject(), props.getConsumer());
        } catch (IOException | JetStreamApiException e) {
            throw new IllegalStateException("Failed to start NATS consumer", e);
        }
    }

    private JetStreamSubscription subscribe(JetStream js, PushSubscribeOptions options)
            throws IOException, JetStreamApiException {
        return js.subscribe(props.getSubject(), dispatcher, this::onMessage, false, options);
    }

    // jnats binds to a durable by name and refuses to subscribe when the stored consumer cannot
    // serve it: SUB-90016 when a supplied field differs from the stored one, SUB-90009 when the
    // stored consumer is a pull consumer. Neither is fixable in place — deliver_subject is
    // immutable — so the durable is dropped and recreated. Messages survive that: the WorkQueue
    // stream keeps them, and DeliverPolicy.All replays whatever is still unacked.
    private static boolean isStaleConsumer(IllegalArgumentException e) {
        String message = e.getMessage();
        return message != null && (message.contains("SUB-90016") || message.contains("SUB-90009"));
    }

    private void onMessage(Message msg) {
        logger.info("NATS message arrived, calling graphUtil to actually send the email..");
        // handler.handle(msg);
        MailPayload payload;
        try {
            payload = mapper.readValue(msg.getData(), MailPayload.class);
        } catch (Exception e) {
            logger.error("Mail queue message carries an invalid payload, dropping it.", e);
            msg.term();
            return;
        }

        try {
            graphUtil.sendOutboundEmail(payload.getToLine(), payload.getCcLine(), payload.getSubject(), payload.getHtmlBody());
            try {
                retireService.recordNoticeDelivered(payload, false, (int) msg.metaData().deliveredCount() - 1);
            } catch (Exception e) {
                // The send is already confirmed; a bookkeeping failure must not flip the outcome.
                logger.warn("Failed to update notice log for mail '{}': {}", payload.getSubject(), e.getMessage());
            }
            msg.ack();                    // success -> message is removed from the queue
            logger.info("Mail sent, subject '{}'.", payload.getSubject());
        } catch (Exception e) {
            logger.warn("Processing failed (delivery #{}), scheduling re-delivery: {}",
                        msg.metaData().deliveredCount(), e.toString());
            if (GraphUtil.isRetryable(e) && msg.metaData().deliveredCount() < props.getMaxDeliver()) {
                // failure -> back to queue, retry later
                msg.nakWithDelay(Duration.ofSeconds(props.getRetryDelaySeconds()));
            } else {
                // Mark the domain log before terming the message: a crash in between leaves the
                // message redelivered and failing again, never a lost failure. Unlike the success
                // hook, exceptions here propagate so the delivery is retried.
                try {
                    retireService.recordNoticeDelivered(payload, true, (int) msg.metaData().deliveredCount() - 1);
                } catch (Exception ae) {
                    // The send is already confirmed; a bookkeeping failure must not flip the outcome.
                    logger.warn("Failed to update notice log for mail '{}': {}", payload.getSubject(), ae.getMessage());
                }
                msg.term();
                logger.error("Mail '{}' permanently failed.", payload.getSubject(), e);
                // TODO: send email to admin
            }
        }
    }

    @Override
    public void stop() {
        running = false;
        if (dispatcher != null && subscription != null) {
            dispatcher.unsubscribe(subscription);  // durable consumer stays on the server
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }
}
