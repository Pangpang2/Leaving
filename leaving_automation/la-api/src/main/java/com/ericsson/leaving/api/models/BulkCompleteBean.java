package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

public class BulkCompleteBean extends TaskCompleteBean {
    @JsonProperty
    private List<Integer> requestIds;

    public BulkCompleteBean() {
        this.requestIds = new ArrayList<>();
    }

    public List<Integer> getRequestIds() {
        return requestIds;
    }

    public void setRequestIds(List<Integer> requestIds) {
        this.requestIds = requestIds;
    }
}
