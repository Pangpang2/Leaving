package com.ericsson.leaving.api.config;

import java.io.IOException;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.nats.client.*;
import io.nats.client.api.RetentionPolicy;
import io.nats.client.api.StorageType;
import io.nats.client.api.StreamConfiguration;

@Configuration 
public class NatsConfig {
    private final Logger logger = LoggerFactory.getLogger(NatsConfig.class);

    @Bean(destroyMethod = "close")
    public Connection natsConnection(NatsProperties props) throws IOException, InterruptedException {
        // Bounded Nats.connect: it walks the server list once and throws on failure.
        // connectReconnectOnConnect with maxReconnects(-1) would block this scheduler thread forever.
        Options options = new Options.Builder()
            .server(props.getUrl())
            .maxReconnects(-1)
            .reconnectWait(Duration.ofSeconds(2))
            .connectionTimeout(Duration.ofSeconds(5))
            .connectionListener((conn, event) ->{
                logger.info("NATS connection event: {}", event);
            })
            .build();
        return Nats.connect(options);
    }

    @Bean
    public JetStreamManagement jetStreamManagement(Connection connection, NatsProperties props)
            throws IOException, JetStreamApiException {
        JetStreamManagement jsm = connection.jetStreamManagement();
        // Create the stream on startup if it doesn't exist yet.
        // File storage = messages survive server restarts (requirement 1).
        StreamConfiguration streamConfig = StreamConfiguration.builder()
            .name(props.getStream())
            .subjects(props.getSubject())   // e.g. orders-events.> — or your own subjects
            .duplicateWindow(Duration.ofSeconds(props.getDuplicateWindowSeconds()))
            .storageType(StorageType.File)
            .retentionPolicy(RetentionPolicy.WorkQueue)
            .build();
        try {
            jsm.addStream(streamConfig);
            logger.info("Created JetStream stream '{}'", props.getStream());
        } catch (JetStreamApiException e) {
            if (e.getApiErrorCode() == 10058) {       // stream name already in use
                jsm.updateStream(streamConfig);
            } else {
                throw e;
            }
        }
        return jsm;
    }
}
