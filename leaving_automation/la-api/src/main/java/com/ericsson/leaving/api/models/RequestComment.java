package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Date;

public class RequestComment {
    @JsonProperty
    private String sender;
    @JsonProperty
    private String content;
    @JsonProperty
    private Date date;

    public String getSender() {
        return sender;
    }

    public void setSender(String sender) {
        this.sender = sender;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Date getDate() {
        return date;
    }

    public void setDate(Date date) {
        this.date = date;
    }
}
