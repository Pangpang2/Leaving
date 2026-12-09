package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

public class WorkflowGroup {
    @JsonProperty
    private String group;
    @JsonProperty
    private List<WorkflowModule> modules;

    public WorkflowGroup() {
        this.modules = new ArrayList<>();
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        this.group = group;
    }

    public List<WorkflowModule> getModules() {
        return modules;
    }

    public void setModules(List<WorkflowModule> modules) {
        this.modules = modules;
    }
}
