package com.ericsson.leaving.api.models;

import com.fasterxml.jackson.annotation.JsonProperty;

public class OverdueSetting {
    @JsonProperty
    private Integer moduleId;
    @JsonProperty
    private String moduleName;
    @JsonProperty
    private Integer repeat;
    @JsonProperty
    private Integer hours;

    public Integer getModuleId() {
        return moduleId;
    }

    public void setModuleId(Integer moduleId) {
        this.moduleId = moduleId;
    }

    public String getModuleName() {
        return moduleName;
    }

    public void setModuleName(String moduleName) {
        this.moduleName = moduleName;
    }

    public Integer getRepeat() {
        return repeat;
    }

    public void setRepeat(Integer repeat) {
        this.repeat = repeat;
    }

    public Integer getHours() {
        return hours;
    }

    public void setHours(Integer hours) {
        this.hours = hours;
    }
}
