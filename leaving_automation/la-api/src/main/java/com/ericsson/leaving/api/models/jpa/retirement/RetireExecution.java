package com.ericsson.leaving.api.models.jpa.retirement;

import jakarta.persistence.*;

@Entity
@Table(name = "LA_RETIRE_EXECUTIONS")
public class RetireExecution {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "itemId")
    private RetireItem item;
    @ManyToOne
    @JoinColumn(name = "defId")
    private RetireWorkflowDef workflowDef;
    @Column
    private String instanceId;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public RetireItem getItem() {
        return item;
    }

    public void setItem(RetireItem item) {
        this.item = item;
    }

    public RetireWorkflowDef getWorkflowDef() {
        return workflowDef;
    }

    public void setWorkflowDef(RetireWorkflowDef workflowDef) {
        this.workflowDef = workflowDef;
    }

    public String getInstanceId() {
        return instanceId;
    }

    public void setInstanceId(String instanceId) {
        this.instanceId = instanceId;
    }
}
