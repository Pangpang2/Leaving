package com.ericsson.leaving.api.models.jpa;

import jakarta.persistence.*;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "LA_WORKFLOW")
public class Workflow {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "legalEntityId")
    private ContentShort legalEntity;
    @ManyToOne
    @JoinColumn(name = "contractTypeId")
    private ContentShort contractType;
    @ManyToOne
    @JoinColumn(name = "leaveReasonId")
    private ContentShort leavingReason;
    @Column
    private String name;
    @Column
    private String createdBy;
    @Column
    private Timestamp createdTime;
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "LA_WORKFLOW_MODULES",
            joinColumns = @JoinColumn(name = "workflowId"),
            inverseJoinColumns = @JoinColumn(name = "moduleId")
    )
    @OrderBy("order ASC")
    private List<ModuleInfo> moduleList;

    public Workflow() {
        this.moduleList = new ArrayList<>();
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public ContentShort getLegalEntity() {
        return legalEntity;
    }

    public void setLegalEntity(ContentShort legalEntity) {
        this.legalEntity = legalEntity;
    }

    public ContentShort getContractType() {
        return contractType;
    }

    public void setContractType(ContentShort contractType) {
        this.contractType = contractType;
    }

    public ContentShort getLeavingReason() {
        return leavingReason;
    }

    public void setLeavingReason(ContentShort leavingReason) {
        this.leavingReason = leavingReason;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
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

    public List<ModuleInfo> getModuleList() {
        return moduleList;
    }

    public void setModuleList(List<ModuleInfo> moduleList) {
        this.moduleList = moduleList;
    }
}
