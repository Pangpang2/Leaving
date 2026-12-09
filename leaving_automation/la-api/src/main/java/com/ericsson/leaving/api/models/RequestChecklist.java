package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;

import java.sql.Date;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RequestChecklist {
    @JsonProperty
    private String submitBy;
    @JsonProperty
    private Timestamp submitTime;
    @JsonProperty
    private String canceledBy;
    @JsonProperty
    private Timestamp cancelTime;
    @JsonProperty
    private String completedBy;
    @JsonProperty
    private Timestamp completeTime;
    @JsonProperty
    private Boolean shouldWait;
    @JsonProperty
    private List<RequestAttachment> attachments;
    @JsonProperty
    private Map<String, String> itemStatusMap;

    public RequestChecklist() {
        this.shouldWait = false;
        this.itemStatusMap = new HashMap<>();
    }

    public String getSubmitBy() {
        return submitBy;
    }

    public void setSubmitBy(String submitBy) {
        this.submitBy = submitBy;
    }

    public Timestamp getSubmitTime() {
        return submitTime;
    }

    public void setSubmitTime(Timestamp submitTime) {
        this.submitTime = submitTime;
    }

    public String getCanceledBy() {
        return canceledBy;
    }

    public void setCanceledBy(String canceledBy) {
        this.canceledBy = canceledBy;
    }

    public Timestamp getCancelTime() {
        return cancelTime;
    }

    public void setCancelTime(Timestamp cancelTime) {
        this.cancelTime = cancelTime;
    }

    public String getCompletedBy() {
        return completedBy;
    }

    public void setCompletedBy(String completedBy) {
        this.completedBy = completedBy;
    }

    public Timestamp getCompleteTime() {
        return completeTime;
    }

    public void setCompleteTime(Timestamp completeTime) {
        this.completeTime = completeTime;
    }

    public Boolean getShouldWait() {
        return shouldWait;
    }

    public void setShouldWait(Boolean shouldWait) {
        this.shouldWait = shouldWait;
    }

    public List<RequestAttachment> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<RequestAttachment> attachments) {
        this.attachments = attachments;
    }

    public Map<String, String> getItemStatusMap() {
        return itemStatusMap;
    }

    public void setItemStatusMap(Map<String, String> itemStatusMap) {
        this.itemStatusMap = itemStatusMap;
    }
}
