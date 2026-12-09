package com.ericsson.leaving.api.models.retire;

import java.sql.Date;

import org.springframework.format.annotation.DateTimeFormat;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;

public class RetireSourceCreateBean {
    @NotBlank(message = "Employee ID cannot be empty!")
    @JsonProperty 
    private String cropId;
    
    @NotNull(message = "Employee DoB cannot be empty!")
    @Past
    @DateTimeFormat(pattern = "yyyy-MM-dd", fallbackPatterns = "yyyy/M/d")
    @JsonProperty
    private Date dateOfBirth;
    
    @NotBlank(message = "Contract Type cannot be empty!")
    @JsonProperty 
    private String contractType;

    @NotNull(message = "Legal Retire Date cannot be empty!")
    @FutureOrPresent
    @DateTimeFormat(pattern = "yyyy-MM-dd", fallbackPatterns = "yyyy/M/d")
    @JsonProperty 
    private Date legalRetireDate;

    @FutureOrPresent
    @DateTimeFormat(pattern = "yyyy-MM-dd", fallbackPatterns = "yyyy/M/d")
    @JsonProperty 
    private Date latestRetireDate;

    public String getCropId() {
        return cropId;
    }

    public void setCropId(String cropId) {
        this.cropId = cropId;
    }

    public Date getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(Date dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public String getContractType() {
        return contractType;
    }

    public void setContractType(String contractType) {
        this.contractType = contractType;
    }

    public Date getLegalRetireDate() {
        return legalRetireDate;
    }

    public void setLegalRetireDate(Date legalRetireDate) {
        this.legalRetireDate = legalRetireDate;
    }

    public Date getLatestRetireDate() {
        return latestRetireDate;
    }

    public void setLatestRetireDate(Date latestRetireDate) {
        this.latestRetireDate = latestRetireDate;
    }
}
