package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

public class WorkflowCreateBean {
    @JsonProperty
    private String name;
    @JsonProperty
    private Integer legal;
    @JsonProperty
    private Integer contract;
    @JsonProperty
    private Integer reason;
    @JsonProperty
    private Integer clone;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getLegal() {
        return legal;
    }

    public void setLegal(Integer legal) {
        this.legal = legal;
    }

    public Integer getContract() {
        return contract;
    }

    public void setContract(Integer contract) {
        this.contract = contract;
    }

    public Integer getReason() {
        return reason;
    }

    public void setReason(Integer reason) {
        this.reason = reason;
    }

    public Integer getClone() {
        return clone;
    }

    public void setClone(Integer clone) {
        this.clone = clone;
    }
}
