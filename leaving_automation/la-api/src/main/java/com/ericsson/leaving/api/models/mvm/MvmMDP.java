package com.ericsson.leaving.api.models.mvm;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Date;

public class MvmMDP {
    @JsonProperty("Owner")
    private String owner;
    @JsonProperty("MobileNumber")
    private String mobile;
    @JsonProperty("SIMCardStatus")
    private String simStatus;
    @JsonProperty("Phonemodel")
    private String model;
    @JsonProperty("PhoneSN")
    private String svcNumber;
    @JsonProperty("PhoneStatus")
    private String phoneStatus;
    @JsonProperty("LastModifyDate")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Date lastModified;

    public String getOwner() {
        return owner;
    }

    public void setOwner(String owner) {
        this.owner = owner;
    }

    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public String getSimStatus() {
        return simStatus;
    }

    public void setSimStatus(String simStatus) {
        this.simStatus = simStatus;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getSvcNumber() {
        return svcNumber;
    }

    public void setSvcNumber(String svcNumber) {
        this.svcNumber = svcNumber;
    }

    public String getPhoneStatus() {
        return phoneStatus;
    }

    public void setPhoneStatus(String phoneStatus) {
        this.phoneStatus = phoneStatus;
    }

    public Date getLastModified() {
        return lastModified;
    }

    public void setLastModified(Date lastModified) {
        this.lastModified = lastModified;
    }
}
