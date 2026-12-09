package com.ericsson.leaving.api.models.retire;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.ericsson.leaving.api.models.RequestComment;
import com.fasterxml.jackson.annotation.JsonProperty;

public class RetireExecutionDetails {
    @JsonProperty
    private Integer leadDays;
    @JsonProperty
    private String status;
    @JsonProperty
    private String module;
    @JsonProperty
    private Map<String, Object> params;
    @JsonProperty
    private List<RequestComment> comments;
    @JsonProperty
    private String assignedTaskId;
    @JsonProperty
    private Boolean supportiveTask;
    @JsonProperty
    private String pending;
    @JsonProperty
    private List<RetireNotification> notifications;

    public RetireExecutionDetails() {
        this.params = new HashMap<>();
        this.notifications = new ArrayList<>();
    }
    
    public Integer getLeadDays() {
        return leadDays;
    }

    public void setLeadDays(Integer leadDays) {
        this.leadDays = leadDays;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getModule() {
        return module;
    }

    public void setModule(String module) {
        this.module = module;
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

    public List<RetireNotification> getNotifications() {
        return notifications;
    }

    public void setNotifications(List<RetireNotification> notifications) {
        this.notifications = notifications;
    }
}
