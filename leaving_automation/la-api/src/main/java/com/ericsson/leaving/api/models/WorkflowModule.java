package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

public class WorkflowModule {
    @JsonProperty
    private String key;
    @JsonProperty
    private String name;
    @JsonProperty
    private Boolean included;

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Boolean getIncluded() {
        return included;
    }

    public void setIncluded(Boolean included) {
        this.included = included;
    }
}
