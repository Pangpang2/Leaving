package com.ericsson.leaving.api.models.jpa.retirement;

import java.sql.Date;
import java.sql.Timestamp;

import com.ericsson.leaving.api.models.enums.RetireSourceStateEnum;
import com.ericsson.leaving.api.models.jpa.EmployeePI;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_RETIRE_SOURCES")
public class RetireSource {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "employeeId")
    private EmployeePI employee;
    @ManyToOne
    @JoinColumn(name = "workflowId")
    private RetireWorkflow workflow;
    @Column
    private Date dateOfBirth;
    @Column
    private String contractType;
    @Column
    private Date legalRetireDate;
    @Column
    private Date latestRetireDate;
    @Column
    private RetireSourceStateEnum sourceState;
    @Column
    private String voidReason;
    @Column
    private Timestamp createTime;
    @Column
    private String createdBy;
    @Column
    private Timestamp lastModifiedTime;
    @Column
    private String lastModifiedBy;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public EmployeePI getEmployee() {
        return employee;
    }

    public void setEmployee(EmployeePI employee) {
        this.employee = employee;
    }

    public RetireWorkflow getWorkflow() {
        return workflow;
    }

    public void setWorkflow(RetireWorkflow workflow) {
        this.workflow = workflow;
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

    public RetireSourceStateEnum getSourceState() {
        return sourceState;
    }

    public void setSourceState(RetireSourceStateEnum sourceState) {
        this.sourceState = sourceState;
    }

    public String getVoidReason() {
        return voidReason;
    }

    public void setVoidReason(String voidReason) {
        this.voidReason = voidReason;
    }

    public Timestamp getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Timestamp createTime) {
        this.createTime = createTime;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Timestamp getLastModifiedTime() {
        return lastModifiedTime;
    }

    public void setLastModifiedTime(Timestamp lastModifiedTime) {
        this.lastModifiedTime = lastModifiedTime;
    }

    public String getLastModifiedBy() {
        return lastModifiedBy;
    }

    public void setLastModifiedBy(String lastModifiedBy) {
        this.lastModifiedBy = lastModifiedBy;
    }
}
