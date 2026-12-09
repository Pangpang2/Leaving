package com.ericsson.leaving.api.models;

import java.time.LocalDate;

import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.fesod.sheet.annotation.format.DateTimeFormat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class RequestImportRow {
    @NotBlank(message = "Contract Type cannot be empty!")
    @ExcelProperty("Contract Type")
    private String contractType;

    @NotBlank(message = "Employee number cannot be empty!")
    @ExcelProperty("Employee number")
    private String employeeNumber;

    @NotBlank(message = "Name cannot be empty!")
    @ExcelProperty("Name")
    private String name;

    // the lookup key of the employee, still stored as cropId in the database
    @NotBlank(message = "Corp. ID cannot be empty!")
    @ExcelProperty("Corp. ID")
    private String cropId;

    @NotBlank(message = "Legal Entity cannot be empty!")
    @ExcelProperty("Legal Entity")
    private String legalEntity;

    @NotBlank(message = "City cannot be empty!")
    @ExcelProperty("City")
    private String city;

    @NotNull(message = "Last Working Date cannot be empty!")
    @ExcelProperty("Last Working Date")
    @DateTimeFormat("yyyy-MM-dd")
    private LocalDate lastWorkingDate;

    @NotBlank(message = "Leaving Reason cannot be empty!")
    @ExcelProperty("Leaving Reason")
    private String leavingReason;

    // the only optional column of the sheet
    @ExcelProperty("Subdivision of Leaving reason")
    private String leavingReasonSubdivision;

    public String getContractType() {
        return contractType;
    }

    public void setContractType(String contractType) {
        this.contractType = contractType;
    }

    public String getEmployeeNumber() {
        return employeeNumber;
    }

    public void setEmployeeNumber(String employeeNumber) {
        this.employeeNumber = employeeNumber;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCropId() {
        return cropId;
    }

    public void setCropId(String cropId) {
        this.cropId = cropId;
    }

    public String getLegalEntity() {
        return legalEntity;
    }

    public void setLegalEntity(String legalEntity) {
        this.legalEntity = legalEntity;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public LocalDate getLastWorkingDate() {
        return lastWorkingDate;
    }

    public void setLastWorkingDate(LocalDate lastWorkingDate) {
        this.lastWorkingDate = lastWorkingDate;
    }

    public String getLeavingReason() {
        return leavingReason;
    }

    public void setLeavingReason(String leavingReason) {
        this.leavingReason = leavingReason;
    }

    public String getLeavingReasonSubdivision() {
        return leavingReasonSubdivision;
    }

    public void setLeavingReasonSubdivision(String leavingReasonSubdivision) {
        this.leavingReasonSubdivision = leavingReasonSubdivision;
    }
}
