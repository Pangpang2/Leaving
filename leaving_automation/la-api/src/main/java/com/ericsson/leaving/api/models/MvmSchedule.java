package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Date;

public class MvmSchedule {
    @JsonProperty
    private String checkType;
    @JsonProperty
    private String employeeCropId;
    @JsonProperty
    private String taskId;
    @JsonProperty
    private Integer failureCount;
    @JsonProperty
    private Date noticedDate;

    public String getCheckType() {
        return checkType;
    }

    public void setCheckType(String checkType) {
        this.checkType = checkType;
    }

    public String getEmployeeCropId() {
        return employeeCropId;
    }

    public void setEmployeeCropId(String employeeCropId) {
        this.employeeCropId = employeeCropId;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public Integer getFailureCount() {
        return failureCount;
    }

    public void setFailureCount(Integer failureCount) {
        this.failureCount = failureCount;
    }

    public Date getNoticedDate() {
        return noticedDate;
    }

    public void setNoticedDate(Date noticedDate) {
        this.noticedDate = noticedDate;
    }
}
