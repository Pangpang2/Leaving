package com.ericsson.leaving.api.models.jpa;

import jakarta.persistence.*;

import java.sql.Date;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Entity
@Table(name = "LA_REQUEST_INFO")
public class RequestInfo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "employeeId")
    private EmployeePI employee;
    @ManyToOne
    @JoinColumn(name = "workflowId")
    private Workflow workflow;
    @Column
    private String city;
    @Column
    private Date noticeReceivedDate;
    @Column
    private Date lastWorkingDate;
    // free text taken from the import sheet, not a metadata reference and not part of the workflow match
    @Column
    private String leavingReasonSubdivision;
    @Column
    private Integer status;
    @Column
    private String delegator;
    @Column
    private Timestamp delegateTime;
    @Column
    private String createdBy;
    @Column
    private Timestamp createdTime;
    @Column
    private Timestamp startTime;
    @Column
    private String submitBy;
    @Column
    private Timestamp submitTime;
    @Column
    private String canceledBy;
    @Column
    private Timestamp cancelTime;
    @Column
    private String completedBy;
    @Column
    private Timestamp completeTime;
    @Column
    private Timestamp messageReceived;
    @OneToMany(mappedBy = "request", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<RequestItem> itemList;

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

    public Workflow getWorkflow() {
        return workflow;
    }

    public void setWorkflow(Workflow workflow) {
        this.workflow = workflow;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public Date getNoticeReceivedDate() {
        return noticeReceivedDate;
    }

    public void setNoticeReceivedDate(Date noticeReceivedDate) {
        this.noticeReceivedDate = noticeReceivedDate;
    }

    public Date getLastWorkingDate() {
        return lastWorkingDate;
    }

    public void setLastWorkingDate(Date lastWorkingDate) {
        this.lastWorkingDate = lastWorkingDate;
    }

    public String getLeavingReasonSubdivision() {
        return leavingReasonSubdivision;
    }

    public void setLeavingReasonSubdivision(String leavingReasonSubdivision) {
        this.leavingReasonSubdivision = leavingReasonSubdivision;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getDelegator() {
        return delegator;
    }

    public void setDelegator(String delegator) {
        this.delegator = delegator;
    }

    public Timestamp getDelegateTime() {
        return delegateTime;
    }

    public void setDelegateTime(Timestamp delegateTime) {
        this.delegateTime = delegateTime;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Timestamp getCreatedTime() {
        return createdTime;
    }

    public void setCreatedTime(Timestamp createdTime) {
        this.createdTime = createdTime;
    }

    public Timestamp getStartTime() {
        return startTime;
    }

    public void setStartTime(Timestamp startTime) {
        this.startTime = startTime;
    }

    public String getSubmitBy() {
        return submitBy;
    }

    public void setSubmitBy(String submitBy) {
        this.submitBy = submitBy;
    }

    public Timestamp getSubmitTime() {
        return submitTime;
    }

    public void setSubmitTime(Timestamp submitTime) {
        this.submitTime = submitTime;
    }

    public String getCanceledBy() {
        return canceledBy;
    }

    public void setCanceledBy(String canceledBy) {
        this.canceledBy = canceledBy;
    }

    public Timestamp getCancelTime() {
        return cancelTime;
    }

    public void setCancelTime(Timestamp cancelTime) {
        this.cancelTime = cancelTime;
    }

    public String getCompletedBy() {
        return completedBy;
    }

    public void setCompletedBy(String completedBy) {
        this.completedBy = completedBy;
    }

    public Timestamp getCompleteTime() {
        return completeTime;
    }

    public void setCompleteTime(Timestamp completeTime) {
        this.completeTime = completeTime;
    }

    public Timestamp getMessageReceived() {
        return messageReceived;
    }

    public void setMessageReceived(Timestamp messageReceived) {
        this.messageReceived = messageReceived;
    }

    public List<RequestItem> getItemList() {
        itemList.sort(Comparator.comparing(a -> a.getModule().getOrder()));
        return itemList;
    }

    public void setItemList(List<RequestItem> itemList) {
        this.itemList = itemList;
    }

    public void clearItemList() {
        this.itemList = new ArrayList<>();
    }
}
