package com.ericsson.leaving.api.models.retire;

import java.util.ArrayList;
import java.util.List;

import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import com.fasterxml.jackson.annotation.JsonProperty;

public class RetireSourceDetails {
    @JsonProperty
    private RetireSource source;
    @JsonProperty
    private List<RetireItemBrief> items;

    public RetireSourceDetails() {
        items = new ArrayList<>();
    }

    public RetireSource getSource() {
        return source;
    }

    public void setSource(RetireSource source) {
        this.source = source;
    }

    public List<RetireItemBrief> getItems() {
        return items;
    }

    public void setItems(List<RetireItemBrief> items) {
        this.items = items;
    }
}
