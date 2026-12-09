package com.ericsson.leaving.api.models.retire;

import java.sql.Date;

import org.springframework.format.annotation.DateTimeFormat;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotNull;

public class RetireItemCreateBean {
    @NotNull(message = "Retirement source cannot be empty!")
    @JsonProperty
    private Integer sourceId;

    // Optional: an admin who already knows the retirement date skips the RetirementDateConfirm stage.
    // The accepted range is the source's [legalRetireDate, latestRetireDate], which only the service
    // can check, so it is validated there rather than by an annotation.
    @DateTimeFormat(pattern = "yyyy-MM-dd", fallbackPatterns = "yyyy/M/d")
    @JsonProperty
    private Date actualRetireDate;

    public Integer getSourceId() {
        return sourceId;
    }

    public void setSourceId(Integer sourceId) {
        this.sourceId = sourceId;
    }

    public Date getActualRetireDate() {
        return actualRetireDate;
    }

    public void setActualRetireDate(Date actualRetireDate) {
        this.actualRetireDate = actualRetireDate;
    }
}
