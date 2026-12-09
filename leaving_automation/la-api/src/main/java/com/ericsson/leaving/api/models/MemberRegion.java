package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

public class MemberRegion {
    @JsonProperty
    private String region;
    @JsonProperty
    private List<MemberEntity> entityConfig;

    public MemberRegion() {
        this.entityConfig = new ArrayList<>();
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public List<MemberEntity> getEntityConfig() {
        return entityConfig;
    }

    public void setEntityConfig(List<MemberEntity> entityConfig) {
        this.entityConfig = entityConfig;
    }
}
