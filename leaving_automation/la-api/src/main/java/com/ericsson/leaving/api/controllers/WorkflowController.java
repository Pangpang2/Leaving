package com.ericsson.leaving.api.controllers;

import com.ericsson.leaving.api.models.WorkflowCreateBean;
import com.ericsson.leaving.api.models.WorkflowDetails;
import com.ericsson.leaving.api.models.WorkflowOverview;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.Workflow;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.WorkflowService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@RestController
@RequestMapping("/workflows")
public class WorkflowController {
    private final Logger logger = LoggerFactory.getLogger(TaskController.class);

    private final WorkflowService workflowService;
    private final RegionGroupService groupService;

    public WorkflowController(WorkflowService workflowService, RegionGroupService groupService) {
        this.workflowService = workflowService;
        this.groupService = groupService;
    }

    @GetMapping
    public ResponseEntity<List<WorkflowOverview>> getWorkflows(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role) {
        List<WorkflowOverview> workflows = new ArrayList<>();
        try {
            for (Workflow workflow : workflowService.getWorkflows()) {
                if (!groupService.hasAccessToLegalEntity(cropId, workflow.getLegalEntity())) {
                    continue;
                }

                if (role != null && !role.isBlank()) {
                    RegionGroup group = groupService.getRegionGroup(cropId.toUpperCase(), role);
                    if (!Objects.equals(group.getId(), workflow.getLegalEntity().getGroup().getId())) {
                        continue;
                    }
                }
                
                WorkflowOverview overview = new WorkflowOverview();
                overview.setId(workflow.getId());
                overview.setName(workflow.getName());
                overview.setLegalEntity(workflow.getLegalEntity().getContent());
                overview.setContractType(workflow.getContractType().getContent());
                overview.setLeaveReason(workflow.getLeavingReason().getContent());
                workflows.add(overview);
            }
            return ResponseEntity.ok(workflows);
        } catch (Exception e) {
            logger.error("Error getting the list of workflows", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @PutMapping()
    public ResponseEntity<Integer> createWorkflow(@RequestHeader String cropId, @RequestBody WorkflowCreateBean bean) {
        logger.info("{} is creating a new workflow with name {}", cropId, bean.getName());
        try {
            Workflow workflow = workflowService.createWorkflow(bean.getName(), bean.getLegal(), bean.getContract(),
                    bean.getReason(), cropId.toUpperCase());
            if (bean.getClone() != null) {
                logger.info("Clone workflow modules from {}", bean.getClone());
                workflowService.cloneModules(bean.getClone(), workflow);
            }
            return ResponseEntity.ok(workflow.getId());
        } catch (Exception e) {
            logger.error("Failed to create workflow", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @GetMapping("/{workflowId}")
    public ResponseEntity<WorkflowDetails> getWorkflowDetails(@PathVariable Integer workflowId) {
        try {
            Optional<Workflow> workflow = workflowService.getWorkflowById(workflowId);
            if (workflow.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
            }
            WorkflowDetails details = new WorkflowDetails();
            details.setName(workflow.get().getName());
            workflowService.updateModuleStatus(workflow.get(), details);
            return ResponseEntity.ok(details);
        } catch (Exception e) {
            logger.error("Error getting the details of workflow " + workflowId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @PostMapping("/{workflowId}")
    public ResponseEntity<Boolean> updateWorkflowDetails(@PathVariable Integer workflowId,
                                                         @RequestBody WorkflowDetails details) {
        try {
            Optional<Workflow> workflow = workflowService.getWorkflowById(workflowId);
            if (workflow.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
            }
            workflowService.updateWorkflow(workflow.get(), details);
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Error updating workflow " + workflowId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }
}
