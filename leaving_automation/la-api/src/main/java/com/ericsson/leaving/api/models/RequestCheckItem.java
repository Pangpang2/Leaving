package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RequestCheckItem {
    @JsonProperty
    private String module;
    @JsonProperty
    private String title;
    @JsonProperty
    private String status;
    @JsonProperty
    private Map<String, Object> params;
    @JsonProperty
    private List<RequestComment> comments;
    @JsonProperty
    private Boolean hasAttachment;
    @JsonProperty
    private List<RequestAttachment> attachments;
    @JsonProperty
    private Integer requestId;
    @JsonProperty
    private String instanceId;
    @JsonProperty
    private String assignedTaskId;
    @JsonProperty
    private Boolean supportiveTask;
    @JsonProperty
    private String pending;

    public RequestCheckItem() {
        this.params = new HashMap<>();
        this.comments = new ArrayList<>();
        this.attachments = new ArrayList<>();
    }

    public String getModule() {
        return module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Map<String, Object> getParams() {
        return params;
    }

    public void setParams(Map<String, Object> params) {
        this.params = params;
    }

    public List<RequestComment> getComments() {
        return comments;
    }

    public void setComments(List<RequestComment> comments) {
        this.comments = comments;
    }

    public Boolean getHasAttachment() {
        return hasAttachment;
    }

    public void setHasAttachment(Boolean hasAttachment) {
        this.hasAttachment = hasAttachment;
    }

    public List<RequestAttachment> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<RequestAttachment> attachments) {
        this.attachments = attachments;
    }

    public Integer getRequestId() {
        return requestId;
    }

    public void setRequestId(Integer requestId) {
        this.requestId = requestId;
    }

    public String getInstanceId() {
        return instanceId;
    }

    public void setInstanceId(String instanceId) {
        this.instanceId = instanceId;
    }

    public String getAssignedTaskId() {
        return assignedTaskId;
    }

    public void setAssignedTaskId(String assignedTaskId) {
        this.assignedTaskId = assignedTaskId;
    }

    public Boolean getSupportiveTask() {
        return supportiveTask;
    }

    public void setSupportiveTask(Boolean supportiveTask) {
        this.supportiveTask = supportiveTask;
    }

    public String getPending() {
        return pending;
    }

    public void setPending(String pending) {
        this.pending = pending;
    }
}
