package com.ericsson.leaving.api.models.mvm;

import com.fasterxml.jackson.annotation.JsonProperty;

public class MvmResponse {
    @JsonProperty("Status")
    private String status;
    @JsonProperty("Message")
    private String message;
    @JsonProperty("Result")
    private MvmResult result;

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public MvmResult getResult() {
        return result;
    }

    public void setResult(MvmResult result) {
        this.result = result;
    }
}
