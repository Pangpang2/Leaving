package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.sql.Date;
import java.util.List;

public class RequestSearchBean {
    @JsonProperty
    private String role;
    @JsonProperty
    private String cropId;
    @JsonProperty
    private String empNum;
    @JsonProperty
    private String name;
    @JsonProperty
    private List<Integer> legalEntity;
    @JsonProperty
    private List<Integer> contractType;
    @JsonProperty
    private List<Integer> leaveReason;
    @JsonProperty
    private List<Integer> requestStatus;
    @JsonProperty
    private List<Integer> handleStatus;
    @JsonProperty
    private Date noticedSince;
    @JsonProperty
    private Date noticedBefore;
    @JsonProperty
    private Date leaveSince;
    @JsonProperty
    private Date leaveBefore;

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getCropId() {
        return (cropId == null) ? null : cropId.toUpperCase();
    }

    public void setCropId(String cropId) {
        this.cropId = cropId;
    }

    public String getEmpNum() {
        return empNum;
    }

    public void setEmpNum(String empNum) {
        this.empNum = empNum;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<Integer> getLegalEntity() {
        return legalEntity;
    }

    public void setLegalEntity(List<Integer> legalEntity) {
        this.legalEntity = legalEntity;
    }

    public List<Integer> getContractType() {
        return contractType;
    }

    public void setContractType(List<Integer> contractType) {
        this.contractType = contractType;
    }

    public List<Integer> getLeaveReason() {
        return leaveReason;
    }

    public void setLeaveReason(List<Integer> leaveReason) {
        this.leaveReason = leaveReason;
    }

    public List<Integer> getRequestStatus() {
        return requestStatus;
    }

    public void setRequestStatus(List<Integer> requestStatus) {
        this.requestStatus = requestStatus;
    }

    public List<Integer> getHandleStatus() {
        return handleStatus;
    }

    public void setHandleStatus(List<Integer> handleStatus) {
        this.handleStatus = handleStatus;
    }

    public Date getNoticedSince() {
        return noticedSince;
    }

    public void setNoticedSince(Date noticedSince) {
        this.noticedSince = noticedSince;
    }

    public Date getNoticedBefore() {
        return noticedBefore;
    }

    public void setNoticedBefore(Date noticedBefore) {
        this.noticedBefore = noticedBefore;
    }

    public Date getLeaveSince() {
        return leaveSince;
    }

    public void setLeaveSince(Date leaveSince) {
        this.leaveSince = leaveSince;
    }

    public Date getLeaveBefore() {
        return leaveBefore;
    }

    public void setLeaveBefore(Date leaveBefore) {
        this.leaveBefore = leaveBefore;
    }
}
