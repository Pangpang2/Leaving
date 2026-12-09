package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

public class WorkflowDetails {
    @JsonProperty
    private String name;
    @JsonProperty
    private List<WorkflowGroup> groups;

    public WorkflowDetails() {
        this.groups = new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<WorkflowGroup> getGroups() {
        return groups;
    }

    public void setGroups(List<WorkflowGroup> groups) {
        this.groups = groups;
    }
}
