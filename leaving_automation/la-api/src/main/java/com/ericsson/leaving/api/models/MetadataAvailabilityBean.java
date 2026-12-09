package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

public class MetadataAvailabilityBean {
    @JsonProperty
    private Boolean available;
    @JsonProperty
    private List<Integer> idList;

    public MetadataAvailabilityBean() {
        this.idList = new ArrayList<>();
    }

    public Boolean getAvailable() {
        return available;
    }

    public void setAvailable(Boolean available) {
        this.available = available;
    }

    public List<Integer> getIdList() {
        return idList;
    }

    public void setIdList(List<Integer> idList) {
        this.idList = idList;
    }
}
