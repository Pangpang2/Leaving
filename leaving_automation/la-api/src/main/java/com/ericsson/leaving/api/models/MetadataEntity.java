package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

public class MetadataEntity {
    @JsonProperty
    private Integer id;
    @JsonProperty
    private String content;
    @JsonProperty
    private String groupName;
    @JsonProperty
    private Boolean available;
    @JsonProperty
    private Map<String, Boolean> authMap;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public Boolean getAvailable() {
        return available;
    }

    public void setAvailable(Boolean available) {
        this.available = available;
    }

    public Map<String, Boolean> getAuthMap() {
        return authMap;
    }

    public void setAuthMap(Map<String, Boolean> authMap) {
        this.authMap = authMap;
    }
}
