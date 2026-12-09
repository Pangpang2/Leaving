package com.ericsson.leaving.api.models.retire;

import java.time.LocalDate;

import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.fesod.sheet.annotation.format.DateTimeFormat;

import jakarta.validation.constraints.*;

public class RetireSourceImportRequest {
    @NotBlank(message = "Employee Number cannot be empty!")
    @ExcelProperty("Employee Number")
    @Size(max = 16, message = "Employee Number must be within 16 chars")
    private String employeeNumber;

    @NotBlank(message = "Employee ID cannot be empty!")
    @ExcelProperty("Employee ID")
    @Size(max = 16, message = "Employee ID must be within 16 chars")
    private String cropId;

    @NotBlank(message = "Employee Name cannot be empty!")
    @ExcelProperty("Employee Name")
    @Size(max = 32, message = "Employee Name must be within 32 chars")
    private String employeeName;

    @NotBlank(message = "Contract Type cannot be empty!")
    @ExcelProperty("Contract Type")
    private String contractType;

    @NotNull(message = "Employee DoB cannot be empty!")
    @ExcelProperty("Date of Birth\n(yyyy-MM-dd)")
    @Past
    @DateTimeFormat("yyyy-MM-dd")
    private LocalDate dateOfBirth;

    @NotNull(message = "Legal Retire Date cannot be empty!")
    @ExcelProperty("Origin Legal Retire Date\n(yyyy-MM-dd)")
    @FutureOrPresent
    @DateTimeFormat("yyyy-MM-dd")
    private LocalDate legalRetireDate;

    @NotNull(message = "Legal Retire Date cannot be empty!")
    @ExcelProperty("Legal Retire Date\n(yyyy-MM-dd)")
    @Future
    @DateTimeFormat("yyyy-MM-dd")
    private LocalDate latestRetireDate;

    @NotBlank(message = "Identity Number cannot be empty!")
    @ExcelProperty("Identity Number")
    private String identity;

    @NotBlank(message = "Gender cannot be empty!")
    @ExcelProperty("Gender")
    @Size(max = 64, message = "Gender must be within 64 chars")
    private String gender;

    @NotBlank(message = "Legal Entity cannot be empty!")
    @ExcelProperty("Legal Entity")
    private String legalEntity;

    @NotBlank(message = "Location cannot be empty!")
    @ExcelProperty("Location")
    private String location;

    public String getEmployeeNumber() {
        return employeeNumber;
    }

    public void setEmployeeNumber(String employeeNumber) {
        this.employeeNumber = employeeNumber;
    }

    public String getCropId() {
        return cropId;
    }

    public void setCropId(String cropId) {
        this.cropId = cropId;
    }

    public String getEmployeeName() {
        return employeeName;
    }

    public void setEmployeeName(String employeeName) {
        this.employeeName = employeeName;
    }

    public String getContractType() {
        return contractType;
    }

    public void setContractType(String contractType) {
        this.contractType = contractType;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public LocalDate getLegalRetireDate() {
        return legalRetireDate;
    }

    public void setLegalRetireDate(LocalDate legalRetireDate) {
        this.legalRetireDate = legalRetireDate;
    }

    public LocalDate getLatestRetireDate() {
        return latestRetireDate;
    }

    public void setLatestRetireDate(LocalDate latestRetireDate) {
        this.latestRetireDate = latestRetireDate;
    }

    public String getIdentity() {
        return identity;
    }

    public void setIdentity(String identity) {
        this.identity = identity;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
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
}
