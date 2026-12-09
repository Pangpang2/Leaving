package com.ericsson.leaving.api.models;

import java.util.List;

import com.ericsson.leaving.api.models.enums.MessageTypeEnum;
import com.fasterxml.jackson.annotation.JsonProperty;

public class MailPayload {
    @JsonProperty
    private MessageTypeEnum messageType;
    @JsonProperty
    private String messageReference;
    @JsonProperty
    private String subject;
    @JsonProperty
    private List<String> toLine;
    @JsonProperty
    private List<String> ccLine;
    @JsonProperty
    private String htmlBody;

    public MailPayload() {}

    public MailPayload(String subject, List<String> toLine, List<String> ccLine, String htmlBody) {
        this.messageType = MessageTypeEnum.PROCESS_MAIL;
        this.messageReference = null;
        this.subject = subject;
        this.toLine = toLine;
        this.ccLine = ccLine;
        this.htmlBody = htmlBody;
    }

    public MailPayload(MessageTypeEnum msgType, String msgRef, String subject, List<String> toLine, List<String> ccLine, String htmlBody) {
        this.messageType = msgType;
        this.messageReference = msgRef;
        this.subject = subject;
        this.toLine = toLine;
        this.ccLine = ccLine;
        this.htmlBody = htmlBody;
    }

    public MessageTypeEnum getMessageType() {
        return messageType;
    }

    public void setMessageType(MessageTypeEnum messageType) {
        this.messageType = messageType;
    }

    public String getMessageReference() {
        return messageReference;
    }

    public void setMessageReference(String messageReference) {
        this.messageReference = messageReference;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public List<String> getToLine() {
        return toLine;
    }

    public void setToLine(List<String> toLine) {
        this.toLine = toLine;
    }

    public List<String> getCcLine() {
        return ccLine;
    }

    public void setCcLine(List<String> ccLine) {
        this.ccLine = ccLine;
    }

    public String getHtmlBody() {
        return htmlBody;
    }

    public void setHtmlBody(String htmlBody) {
        this.htmlBody = htmlBody;
    }
}
