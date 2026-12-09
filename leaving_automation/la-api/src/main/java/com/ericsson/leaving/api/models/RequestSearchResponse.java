package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.LinkedList;
import java.util.List;

public class RequestSearchResponse {
    @JsonProperty
    private Integer total;
    @JsonProperty
    private List<RequestOverview> results;

    public RequestSearchResponse() {
        this.total = 0;
        this.results = new LinkedList<>();
    }

    public Integer getTotal() {
        return total;
    }

    public void setTotal(Integer total) {
        this.total = total;
    }

    public List<RequestOverview> getResults() {
        return results;
    }

    public void setResults(List<RequestOverview> results) {
        this.results = results;
    }
}
