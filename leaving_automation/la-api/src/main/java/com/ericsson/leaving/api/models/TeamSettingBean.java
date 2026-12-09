package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

public class TeamSettingBean {
    @JsonProperty
    private String contactType;
    @JsonProperty
    private String defaultMail;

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
}
