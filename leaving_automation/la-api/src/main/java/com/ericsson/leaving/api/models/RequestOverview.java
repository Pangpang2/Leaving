package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.sql.Date;
import java.sql.Timestamp;

public class RequestOverview {
    @JsonProperty
    private Integer id;
    @JsonProperty
    private String employeeCropId;
    @JsonProperty
    private String employeeNumber;
    @JsonProperty
    private String employeeName;
    @JsonProperty
    private String city;
    @JsonProperty
    private String legalEntity;
    @JsonProperty
    private String contractType;
    @JsonProperty
    private String leaveReason;
    @JsonProperty
    private Date noticedDate;
    @JsonProperty
    private Date lastWorkingDate;
    @JsonProperty
    private Integer requestStatus;
    @JsonProperty
    private Integer handleStatus;
    @JsonProperty
    private String delegator;
    @JsonProperty
    private Integer completedItemCount;
    @JsonProperty
    private Integer totalItemCount;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getEmployeeCropId() {
        return employeeCropId;
    }

    public void setEmployeeCropId(String employeeCropId) {
        this.employeeCropId = employeeCropId;
    }

    public String getEmployeeNumber() {
        return employeeNumber;
    }

    public void setEmployeeNumber(String employeeNumber) {
        this.employeeNumber = employeeNumber;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public void setEmployeeName(String employeeName) {
        this.employeeName = employeeName;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getLegalEntity() {
        return legalEntity;
    }

    public void setLegalEntity(String legalEntity) {
        this.legalEntity = legalEntity;
    }

    public String getContractType() {
        return contractType;
    }

    public void setContractType(String contractType) {
        this.contractType = contractType;
    }

    public String getLeaveReason() {
        return leaveReason;
    }

    public void setLeaveReason(String leaveReason) {
        this.leaveReason = leaveReason;
    }

    public Date getNoticedDate() {
        return noticedDate;
    }

    public void setNoticedDate(Date noticedDate) {
        this.noticedDate = noticedDate;
    }

    public Date getLastWorkingDate() {
        return lastWorkingDate;
    }

    public void setLastWorkingDate(Date lastWorkingDate) {
        this.lastWorkingDate = lastWorkingDate;
    }

    public Integer getRequestStatus() {
        return requestStatus;
    }

    public void setRequestStatus(Integer requestStatus) {
        this.requestStatus = requestStatus;
    }

    public Integer getHandleStatus() {
        return handleStatus;
    }

    public void setHandleStatus(Integer handleStatus) {
        this.handleStatus = handleStatus;
    }

    public String getDelegator() {
        return delegator;
    }

    public void setDelegator(String delegator) {
        this.delegator = delegator;
    }

    public Integer getCompletedItemCount() {
        return completedItemCount;
    }

    public void setCompletedItemCount(Integer completedItemCount) {
        this.completedItemCount = completedItemCount;
    }

    public Integer getTotalItemCount() {
        return totalItemCount;
    }

    public void setTotalItemCount(Integer totalItemCount) {
        this.totalItemCount = totalItemCount;
    }
}
