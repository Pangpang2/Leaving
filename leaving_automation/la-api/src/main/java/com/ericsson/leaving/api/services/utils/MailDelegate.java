package com.ericsson.leaving.api.services.utils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

import javax.mail.internet.AddressException;
import javax.mail.internet.InternetAddress;

import org.activiti.bpmn.model.FieldExtension;
import org.activiti.bpmn.model.ServiceTask;
import org.activiti.engine.delegate.DelegateExecution;
import org.activiti.engine.delegate.JavaDelegate;
import org.apache.commons.text.StringSubstitutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.ericsson.leaving.api.config.NatsProperties;
import com.ericsson.leaving.api.models.MailPayload;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.nats.client.Connection;
import io.nats.client.JetStream;
import io.nats.client.JetStreamApiException;
import io.nats.client.impl.Headers;


@Service("mailDelegate")
public class MailDelegate implements JavaDelegate {
    private final Logger logger = LoggerFactory.getLogger(MailDelegate.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final Queue<MailPayload> pending = new ConcurrentLinkedQueue<>();

    private final JetStream jetStream;
    private final NatsProperties props;

    public MailDelegate(Connection connection, NatsProperties props) throws IOException {
        this.jetStream = connection.jetStream();
        this.props = props;
    }

    @Override
    public void execute(DelegateExecution execution) {
        Map<String, String> variableMap = new HashMap<>();
        execution.getParent().getVariableInstances().forEach((key, var) -> {
            variableMap.put(key, var.getTextValue());
        });

        var flowElement = execution.getCurrentFlowElement();
        if (flowElement instanceof ServiceTask task) {
            List<FieldExtension> fields = task.getFieldExtensions();

            Map<String, String> mailParams = getMailParams(fields, variableMap);
            String to = mailParams.getOrDefault("to", null);
            String cc = mailParams.getOrDefault("cc", null);
            String subject = mailParams.getOrDefault("subject", null);
            String html = mailParams.getOrDefault("html", null);

            if (subject != null) {
                subject = subject.replace("_", " ");
            }

            // check recipient list
            List<String> toFiltered = checkRecipients(to);
            List<String> ccFiltered = checkRecipients(cc);

            if (toFiltered == null || toFiltered.isEmpty()) {
                logger.warn("No valid recipient for mail '{}', skipping.", subject);
                return;
            }
            // Enqueue instead of sending inline: the queue owns throttling and retries.
            MailPayload payload = new MailPayload(subject, toFiltered, ccFiltered, html);
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        publishNatsMessage(payload);
                    }
                });
            } else {
                publishNatsMessage(payload);
            }
        }
    }

    private Map<String, String> getMailParams(List<FieldExtension> fields, Map<String, String> variableMap) {
        Map<String, String> mailParams = new HashMap<>();
        StringSubstitutor substitutor = new StringSubstitutor(variableMap, "${", "}");
        substitutor.setEnableSubstitutionInVariables(true);

        for (FieldExtension field : fields) {
            String expression = field.getExpression();
            mailParams.put(field.getFieldName(), substitutor.replace(expression));
        }

        return mailParams;
    }

    private List<String> checkRecipients(String recipients) {
        if (recipients == null || recipients.isEmpty()) {
            return null;
        }

        List<String> filtered = new ArrayList<>();
        for (String recipient : recipients.split(",")) {
            // check email validity
            if (isValidEmail(recipient)) {
                filtered.add(recipient);
            }
        }

        return filtered;
    }

    private boolean isValidEmail(String email) {
        if (email == null) {
            return false;
        }
        try {
            InternetAddress emailAddr = new InternetAddress(email);
            emailAddr.validate();
            return true;
        } catch (AddressException ex) {
            return false;
        }
    }

    public void publishNatsMessage(MailPayload payload) {
        try {
            if (jetStream == null) {
                pending.offer(payload);
                logger.warn("NATS is not ready, mail '{}' parked ({} pending).", payload.getSubject(), pending.size());
                return;
            }

            // Nats-Msg-Id lets the broker dedup repeated enqueues of the same bizRef within duplicateWindow.
            Headers headers = new Headers();
            if (payload.getMessageReference() != null) {
                headers.put("Nats-Msg-Id", payload.getMessageType() + ":" + payload.getMessageReference());
            }

            // Sync publish: the PublishAck confirms the message is persisted in the stream.
            String jsonPayload = mapper.writeValueAsString(payload);
            jetStream.publish(props.getSubject(), headers, jsonPayload.getBytes(StandardCharsets.UTF_8));
            // Every mail funnels through here (process mail nodes and notice rules alike), so the body is
            // logged once at the point it is durably queued rather than at each caller.
            logger.info("Mail message has been published to NATS queue. Subject: {}. To: {} Html body: {}",
                    payload.getSubject(), payload.getToLine(), payload.getHtmlBody());
        } catch (IOException | JetStreamApiException e) {
            pending.offer(payload);
            logger.info("Mail message publish failed, added to pending queue. Subject: {}", payload.getSubject());
        }
    }

    public void drainPending() {
        if (pending.isEmpty()) {
            logger.info("Pending queue is empty, exiting now.");
            return;
        }
        if (jetStream == null) {
            logger.warn("NATS is still not available. Pending queue size: {}", pending.size());
            return;
        }
        // Bounded by the size at entry: if NATS drops mid-drain, publish re-parks the payload
        // and the loop must not spin on it. Single scheduler thread, so poll is never concurrent.
        int drained = 0;
        for (int n = pending.size(); n > 0; n--) {
            MailPayload payload = pending.poll();
            if (payload == null) {
                break;
            }
            publishNatsMessage(payload);
            drained++;
        }
        logger.info("Drained {} parked mail(s), {} still pending.", drained, pending.size());
    }
}
