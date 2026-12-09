package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.LinkedList;
import java.util.List;

public class SearchResponse<T> {
    @JsonProperty
    private Integer total;
    @JsonProperty
    private List<T> results;

    public SearchResponse() {
        this.total = 0;
        this.results = new LinkedList<>();
    }

    public Integer getTotal() {
        return total;
    }

    public void setTotal(Integer total) {
        this.total = total;
    }

    public List<T> getResults() {
        return results;
    }

    public void setResults(List<T> results) {
        this.results = results;
    }
}
