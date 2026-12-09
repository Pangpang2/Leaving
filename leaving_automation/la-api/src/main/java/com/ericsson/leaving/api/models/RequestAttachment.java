package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

public class RequestAttachment {
    @JsonProperty
    private String id;
    @JsonProperty
    private String name;
    @JsonProperty
    private String owner;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getOwner() {
        return owner;
    }

    public void setOwner(String owner) {
        this.owner = owner;
    }
}
