package com.ericsson.leaving.api.models.retire;

import java.sql.Date;
import java.sql.Timestamp;

import com.fasterxml.jackson.annotation.JsonProperty;

public class RetireItemBrief {
    @JsonProperty
    private Integer id;
    @JsonProperty
    private String employeeCropId;
    @JsonProperty
    private String employeeNumber;
    @JsonProperty
    private String employeeName;
    @JsonProperty
    private Date employeeBirthday;
    @JsonProperty
    private Timestamp createTime;
    @JsonProperty
    private String createdBy;
    @JsonProperty
    private Date legalRetireDate;
    @JsonProperty
    private Date latestRetireDate;
    @JsonProperty
    private Date actualRetireDate;
    @JsonProperty
    private Long remainingDays;
    @JsonProperty
    private String status;
    @JsonProperty
    private Integer handleStatus;
    @JsonProperty
    private String voidReason;
    @JsonProperty
    private String fescoReviewResult;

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

    public Date getEmployeeBirthday() {
        return employeeBirthday;
    }

    public void setEmployeeBirthday(Date employeeBirthday) {
        this.employeeBirthday = employeeBirthday;
    }

    public Timestamp getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Timestamp createTime) {
        this.createTime = createTime;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Date getLegalRetireDate() {
        return legalRetireDate;
    }

    public void setLegalRetireDate(Date legalRetireDate) {
        this.legalRetireDate = legalRetireDate;
    }

    public Date getLatestRetireDate() {
        return latestRetireDate;
    }

    public void setLatestRetireDate(Date latestRetireDate) {
        this.latestRetireDate = latestRetireDate;
    }

    public Date getActualRetireDate() {
        return actualRetireDate;
    }

    public void setActualRetireDate(Date actualRetireDate) {
        this.actualRetireDate = actualRetireDate;
    }

    public Long getRemainingDays() {
        return remainingDays;
    }

    public void setRemainingDays(Long remainingDays) {
        this.remainingDays = remainingDays;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getHandleStatus() {
        return handleStatus;
    }

    public void setHandleStatus(Integer handleStatus) {
        this.handleStatus = handleStatus;
    }

    public String getVoidReason() {
        return voidReason;
    }

    public void setVoidReason(String voidReason) {
        this.voidReason = voidReason;
    }

    public String getFescoReviewResult() {
        return fescoReviewResult;
    }

    public void setFescoReviewResult(String fescoReviewResult) {
        this.fescoReviewResult = fescoReviewResult;
    }
}
