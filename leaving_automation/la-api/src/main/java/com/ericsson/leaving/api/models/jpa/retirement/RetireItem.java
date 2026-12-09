package com.ericsson.leaving.api.models.jpa.retirement;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import com.ericsson.leaving.api.models.jpa.RequestInfo;
import com.ericsson.leaving.api.models.retire.RetireItemBrief;
import com.fasterxml.jackson.annotation.JsonIgnore;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_RETIRE_ITEMS")
public class RetireItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "sourceId")
    private RetireSource source;
    @ManyToOne
    @JoinColumn(name = "curStateDefId")
    private RetireWorkflowDef currentState;
    @Column 
    private Date actualRetireDate;
    @Column
    private Boolean completed;
    @Column
    private String voidReason;
    // Decision of the RetirementReviewCBC step ("approve"/"reject"). The review process ends either way,
    // so this column - not the process state - is the authoritative record, and an admin may amend it.
    @Column
    private String fescoReviewResult;
    @Column
    private Timestamp createTime;
    @Column
    private String createdBy;
    @Column
    private Timestamp lastModifiedTime;
    @Column
    private String lastModifiedBy;
    @ManyToOne
    @JoinColumn(name = "leaveReqId")
    private RequestInfo leaveRequest;
    @OneToMany(mappedBy = "item", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<RetireExecution> executions;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public RetireSource getSource() {
        return source;
    }

    public void setSource(RetireSource source) {
        this.source = source;
    }

    public RetireWorkflowDef getCurrentState() {
        return currentState;
    }

    public void setCurrentState(RetireWorkflowDef currentState) {
        this.currentState = currentState;
    }

    public Date getActualRetireDate() {
        return actualRetireDate;
    }

    public void setActualRetireDate(Date actualRetireDate) {
        this.actualRetireDate = actualRetireDate;
    }

    public Boolean getCompleted() {
        return completed;
    }

    public void setCompleted(Boolean completed) {
        this.completed = completed;
    }

    public String getVoidReason() {
        return voidReason;
    }

    public void setVoidReason(String voidReason) {
        this.voidReason = voidReason;
    }

    public String getFescoReviewResult() {
        return fescoReviewResult;
    }

    public void setFescoReviewResult(String fescoReviewResult) {
        this.fescoReviewResult = fescoReviewResult;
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

    public RequestInfo getLeaveRequest() {
        return leaveRequest;
    }

    public void setLeaveRequest(RequestInfo leaveRequest) {
        this.leaveRequest = leaveRequest;
    }

    public List<RetireExecution> getExecutions() {
        return executions;
    }

    public void setExecutions(List<RetireExecution> executions) {
        this.executions = executions;
    }

    @JsonIgnore
    public RetireItemBrief toItemBrief(LocalDate today) {
        RetireItemBrief brief = new RetireItemBrief();
        brief.setId(this.getId());
        brief.setEmployeeCropId(this.getSource().getEmployee().getCropId());
        brief.setEmployeeNumber(this.getSource().getEmployee().getEmployeeNumber());
        brief.setEmployeeName(this.getSource().getEmployee().getCropName());
        brief.setEmployeeBirthday(this.getSource().getDateOfBirth());
        brief.setCreateTime(this.getCreateTime());
        brief.setCreatedBy(this.getCreatedBy());
        brief.setLegalRetireDate(this.getSource().getLegalRetireDate());
        brief.setLatestRetireDate(this.getSource().getLatestRetireDate());
        brief.setActualRetireDate(this.getActualRetireDate());
        if (Boolean.TRUE.equals(this.getCompleted())) {
            brief.setStatus(StringUtils.isNotBlank(this.getVoidReason()) ? "Cancelled" : "Completed");
            brief.setRemainingDays(0L);
        } else {
            brief.setStatus("In Progress");
            Date targetDate = getTargetDate();
            if (targetDate != null) {
                brief.setRemainingDays(ChronoUnit.DAYS.between(today, targetDate.toLocalDate()));
            }
        }
        brief.setHandleStatus(-1);
        brief.setVoidReason(this.getVoidReason());
        brief.setFescoReviewResult(this.getFescoReviewResult());
        return brief;
    }

    @JsonIgnore
    public Date getTargetDate() {
        return this.getActualRetireDate() != null
            ? this.getActualRetireDate() : this.getSource().getLegalRetireDate();
    }
}
