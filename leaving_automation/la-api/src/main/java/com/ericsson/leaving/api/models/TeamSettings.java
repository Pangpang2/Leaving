package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public class TeamSettings {
    @JsonProperty
    private Integer id;
    @JsonProperty
    private String name;
    @JsonProperty
    private String idmRole;
    @JsonProperty
    private String contactType;
    @JsonProperty
    private String defaultMail;
    @JsonProperty
    private List<TeamModule> modules;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getIdmRole() {
        return idmRole;
    }

    public void setIdmRole(String idmRole) {
        this.idmRole = idmRole;
    }

    public String getContactType() {
        return contactType;
    }

    public void setContactType(String contactType) {
        this.contactType = contactType;
    }

    public String getDefaultMail() {
        return defaultMail;
    }

    public void setDefaultMail(String defaultMail) {
        this.defaultMail = defaultMail;
    }

    public List<TeamModule> getModules() {
        return modules;
    }

    public void setModules(List<TeamModule> modules) {
        this.modules = modules;
    }
}
