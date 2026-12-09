package com.ericsson.leaving.api.models.retire;

import java.sql.Date;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public class RetireItemSearchBean {
    @JsonProperty
    private String role;
    @JsonProperty
    private String cropId;
    @JsonProperty
    private String empNum;
    @JsonProperty
    private String name;
    @JsonProperty
    private List<String> legalEntity;
    @JsonProperty
    private List<String> contractType;
    @JsonProperty
    private Boolean activeOnly;
    @JsonProperty
    private List<Integer> handleStatus;
    @JsonProperty
    private Date legalDateSince;
    @JsonProperty
    private Date legalDateBefore;
    @JsonProperty
    private Date actualDateSince;
    @JsonProperty
    private Date actualDateBefore;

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

    public List<String> getLegalEntity() {
        return legalEntity;
    }

    public void setLegalEntity(List<String> legalEntity) {
        this.legalEntity = legalEntity;
    }

    public List<String> getContractType() {
        return contractType;
    }

    public void setContractType(List<String> contractType) {
        this.contractType = contractType;
    }

    public Boolean getActiveOnly() {
        return activeOnly;
    }

    public void setActiveOnly(Boolean activeOnly) {
        this.activeOnly = activeOnly;
    }

    public List<Integer> getHandleStatus() {
        return handleStatus;
    }

    public void setHandleStatus(List<Integer> handleStatus) {
        this.handleStatus = handleStatus;
    }

    public Date getLegalDateSince() {
        return legalDateSince;
    }

    public void setLegalDateSince(Date legalDateSince) {
        this.legalDateSince = legalDateSince;
    }

    public Date getLegalDateBefore() {
        return legalDateBefore;
    }

    public void setLegalDateBefore(Date legalDateBefore) {
        this.legalDateBefore = legalDateBefore;
    }

    public Date getActualDateSince() {
        return actualDateSince;
    }

    public void setActualDateSince(Date actualDateSince) {
        this.actualDateSince = actualDateSince;
    }

    public Date getActualDateBefore() {
        return actualDateBefore;
    }

    public void setActualDateBefore(Date actualDateBefore) {
        this.actualDateBefore = actualDateBefore;
    }

}
