package com.ericsson.leaving.api.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "nats")
public class NatsProperties {
    private String url;
    private String stream;
    private String consumer;
    private String subject;
    private int ackWaitSeconds = 360;
    private int retryDelaySeconds = 30;
    private int maxDeliver = 10;
    private int duplicateWindowSeconds = 900;

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getStream() {
        return stream;
    }

    public void setStream(String stream) {
        this.stream = stream;
    }

    public String getConsumer() {
        return consumer;
    }

    public void setConsumer(String consumer) {
        this.consumer = consumer;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public int getAckWaitSeconds() {
        return ackWaitSeconds;
    }

    public void setAckWaitSeconds(int ackWaitSeconds) {
        this.ackWaitSeconds = ackWaitSeconds;
    }

    public int getRetryDelaySeconds() {
        return retryDelaySeconds;
    }

    public void setRetryDelaySeconds(int retryDelaySeconds) {
        this.retryDelaySeconds = retryDelaySeconds;
    }

    public int getMaxDeliver() {
        return maxDeliver;
    }

    public void setMaxDeliver(int maxDeliver) {
        this.maxDeliver = maxDeliver;
    }

    public int getDuplicateWindowSeconds() {
        return duplicateWindowSeconds;
    }

    public void setDuplicateWindowSeconds(int duplicateWindowSeconds) {
        this.duplicateWindowSeconds = duplicateWindowSeconds;
    }
}
