package com.ericsson.leaving.api.services;

import com.ericsson.leaving.api.models.WorkflowDetails;
import com.ericsson.leaving.api.models.jpa.Workflow;

import java.util.List;
import java.util.Optional;

public interface WorkflowService {
    List<Workflow> getWorkflows();
    Workflow createWorkflow(String name, Integer legalId, Integer contractId, Integer reasonId, String createdBy);
    void cloneModules(Integer sourceWorkflowId, Workflow targetWorkflow);
    Optional<Workflow> getWorkflowById(Integer workflowId);
    void updateModuleStatus(Workflow workflow, WorkflowDetails details);
    void updateWorkflow(Workflow workflow, WorkflowDetails details);
}
