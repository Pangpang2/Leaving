package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.*;

public class MemberEntity {
    @JsonProperty
    private Integer entityId;
    @JsonProperty
    private String entityName;
    @JsonProperty
    private List<MemberAuth> authList;

    public MemberEntity() {
        this.authList = new ArrayList<>();
    }

    public Integer getEntityId() {
        return entityId;
    }

    public void setEntityId(Integer entityId) {
        this.entityId = entityId;
    }

    public String getEntityName() {
        return entityName;
    }

    public void setEntityName(String entityName) {
        this.entityName = entityName;
    }

    public List<MemberAuth> getAuthList() {
        authList.sort(Comparator.comparing(MemberAuth::getAuthDesc));
        return authList;
    }

    public void setAuthList(List<MemberAuth> authList) {
        this.authList = authList;
    }
}
