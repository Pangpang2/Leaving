package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

public class RequestCheckGroup {
    @JsonProperty
    private String group;
    @JsonProperty
    private List<RequestCheckItem> items;

    public RequestCheckGroup() {
        this.items = new ArrayList<>();
    }

    public String getGroup() {
        return group;
    }

    public void setGroup(String group) {
        this.group = group;
    }

    public List<RequestCheckItem> getItems() {
        return items;
    }

    public void setItems(List<RequestCheckItem> items) {
        this.items = items;
    }
}
