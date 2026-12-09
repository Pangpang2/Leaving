package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

public class UserPI {
    @JsonProperty
    private String name;
    @JsonProperty
    private String idNum;
    @JsonProperty
    private String phone;
    @JsonProperty
    private String email;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getIdNum() {
        return idNum;
    }

    public void setIdNum(String idNum) {
        this.idNum = idNum;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
