package com.ericsson.leaving.api.models.retire;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public class RetireItemDetails {
    @JsonProperty
    private RetireItemBrief brief;
    @JsonProperty
    private List<RetireExecutionDetails> executions;
    @JsonProperty
    private Boolean leaveTriggered;

    public RetireItemDetails() {
        this.executions = new ArrayList<>();
    }

    public RetireItemBrief getBrief() {
        return brief;
    }

    public void setBrief(RetireItemBrief brief) {
        this.brief = brief;
    }

    public List<RetireExecutionDetails> getExecutions() {
        return executions;
    }

    public void setExecutions(List<RetireExecutionDetails> executions) {
        this.executions = executions;
    }

    public Boolean getLeaveTriggered() {
        return leaveTriggered;
    }

    public void setLeaveTriggered(Boolean leaveTriggered) {
        this.leaveTriggered = leaveTriggered;
    }
}
