package com.ericsson.leaving.api.models.retire;

import java.sql.Timestamp;

import com.fasterxml.jackson.annotation.JsonProperty;

public class RetireNotification {
    @JsonProperty
    private String subject;
    @JsonProperty
    private String to;
    @JsonProperty
    private String cc;
    @JsonProperty
    private Boolean error;
    @JsonProperty
    private Timestamp sentTime;

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getTo() {
        return to;
    }

    public void setTo(String to) {
        this.to = to;
    }

    public String getCc() {
        return cc;
    }

    public void setCc(String cc) {
        this.cc = cc;
    }

    public Boolean getError() {
        return error;
    }

    public void setError(Boolean error) {
        this.error = error;
    }

    public Timestamp getSentTime() {
        return sentTime;
    }

    public void setSentTime(Timestamp sentTime) {
        this.sentTime = sentTime;
    }
}
