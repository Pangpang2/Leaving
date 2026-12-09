package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class RequestDetails {
    @JsonProperty
    private String employeeCropId;
    @JsonProperty
    private String employeeName;
    @JsonProperty
    private String legalEntity;
    @JsonProperty
    private String contractType;
    @JsonProperty
    private Boolean submitted;
    @JsonProperty
    private Integer completedItemCount;
    @JsonProperty
    private Integer totalItemCount;
    @JsonProperty
    private List<RequestCheckGroup> groups;

    public RequestDetails() {
        groups = new ArrayList<>();
    }

    public String getEmployeeCropId() {
        return employeeCropId;
    }

    public void setEmployeeCropId(String employeeCropId) {
        this.employeeCropId = employeeCropId;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public void setEmployeeName(String employeeName) {
        this.employeeName = employeeName;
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

    public Boolean getSubmitted() {
        return submitted;
    }

    public void setSubmitted(Boolean submitted) {
        this.submitted = submitted;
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

    public List<RequestCheckGroup> getGroups() {
        return groups;
    }

    public void setGroups(List<RequestCheckGroup> groups) {
        this.groups = groups;
    }

    public void appendItem(String group, RequestCheckItem item) {
        Optional<RequestCheckGroup> curGroup = this.groups.stream().filter(cg -> cg.getGroup().equalsIgnoreCase(group)).findAny();
        if (curGroup.isPresent()) {
            curGroup.get().getItems().add(item);
        } else {
            RequestCheckGroup newGroup = new RequestCheckGroup();
            newGroup.setGroup(group);
            newGroup.getItems().add(item);
            this.groups.add(newGroup);
        }
    }
}
