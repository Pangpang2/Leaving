package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.sql.Date;
import java.sql.Timestamp;

public class RequestCreateBean {
    @JsonProperty
    private String contractType;
    @JsonProperty
    private String employeeNumber;
    @JsonProperty
    private String name;
    @JsonProperty
    private String cropId;
    @JsonProperty
    private String lineManager;
    @JsonProperty
    private String legalEntity;
    @JsonProperty
    private String city;
    @JsonIgnore
    private Timestamp noticeDate;
    @JsonProperty
    private Date lastWorkingDate;
    @JsonProperty
    private String leavingReason;
    @JsonProperty
    private String leavingReasonSubdivision;

    public String getContractType() {
        return contractType;
    }

    public void setContractType(String contractType) {
        this.contractType = contractType;
    }

    public String getEmployeeNumber() {
        return employeeNumber;
    }

    public void setEmployeeNumber(String employeeNumber) {
        this.employeeNumber = employeeNumber;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCropId() {
        return cropId.toUpperCase();
    }

    public void setCropId(String cropId) {
        this.cropId = cropId;
    }

    public String getLineManager() {
        return lineManager;
    }

    public void setLineManager(String lineManager) {
        this.lineManager = lineManager;
    }

    public String getLegalEntity() {
        return legalEntity;
    }

    public void setLegalEntity(String legalEntity) {
        this.legalEntity = legalEntity;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public Timestamp getNoticeDate() {
        return noticeDate;
    }

    public void setNoticeDate(Timestamp noticeDate) {
        this.noticeDate = noticeDate;
    }

    public Date getLastWorkingDate() {
        return lastWorkingDate;
    }

    public void setLastWorkingDate(Date lastWorkingDate) {
        this.lastWorkingDate = lastWorkingDate;
    }

    public String getLeavingReason() {
        return leavingReason;
    }

    public void setLeavingReason(String leavingReason) {
        this.leavingReason = leavingReason;
    }

    public String getLeavingReasonSubdivision() {
        return leavingReasonSubdivision;
    }

    public void setLeavingReasonSubdivision(String leavingReasonSubdivision) {
        this.leavingReasonSubdivision = leavingReasonSubdivision;
    }
}
