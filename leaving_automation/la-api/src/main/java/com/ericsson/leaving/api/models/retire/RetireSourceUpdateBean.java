package com.ericsson.leaving.api.models.retire;

import java.sql.Date;

import org.springframework.format.annotation.DateTimeFormat;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

public class RetireSourceUpdateBean {
    @Size(max = 32, message = "Employee Name must be within 32 chars")
    @JsonProperty
    private String employeeName;

    @Size(max = 16, message = "Employee Number must be within 16 chars")
    @JsonProperty
    private String employeeNumber;

    @JsonProperty
    private String legalEntity;

    @JsonProperty
    private String location;

    @Size(max = 64, message = "Gender must be within 64 chars")
    @JsonProperty
    private String gender;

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

    public String getEmployeeName() {
        return employeeName;
    }

    public void setEmployeeName(String employeeName) {
        this.employeeName = employeeName;
    }

    public String getEmployeeNumber() {
        return employeeNumber;
    }

    public void setEmployeeNumber(String employeeNumber) {
        this.employeeNumber = employeeNumber;
    }

    public String getLegalEntity() {
        return legalEntity;
    }

    public void setLegalEntity(String legalEntity) {
        this.legalEntity = legalEntity;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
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
