package com.ericsson.leaving.api.models.jpa.retirement;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_RETIRE_WORKFLOW_DEF")
public class RetireWorkflowDef {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "workflowId")
    private RetireWorkflow workflow;
    @Column
    private Integer leadDays;
    @ManyToOne
    @JoinColumn(name = "moduleId")
    private RetireModule module;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public RetireWorkflow getWorkflow() {
        return workflow;
    }

    public void setWorkflow(RetireWorkflow workflow) {
        this.workflow = workflow;
    }

    public Integer getLeadDays() {
        return leadDays;
    }

    public void setLeadDays(Integer leadDays) {
        this.leadDays = leadDays;
    }

    public RetireModule getModule() {
        return module;
    }

    public void setModule(RetireModule module) {
        this.module = module;
    }
}
