package com.ericsson.leaving.api.services.impl;

import com.ericsson.leaving.api.models.WorkflowDetails;
import com.ericsson.leaving.api.models.WorkflowGroup;
import com.ericsson.leaving.api.models.WorkflowModule;
import com.ericsson.leaving.api.models.jpa.ModuleInfo;
import com.ericsson.leaving.api.models.jpa.Workflow;
import com.ericsson.leaving.api.services.WorkflowService;
import com.ericsson.leaving.api.services.repo.ContentShortRepository;
import com.ericsson.leaving.api.services.repo.ModuleRepository;
import com.ericsson.leaving.api.services.repo.WorkflowRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class WorkflowServiceImpl implements WorkflowService {
    private final WorkflowRepository workflowRepo;
    private final ModuleRepository moduleRepo;
    private final ContentShortRepository contentRepo;

    public WorkflowServiceImpl(WorkflowRepository workflowRepo, ModuleRepository moduleRepo,
                               ContentShortRepository contentRepo) {
        this.workflowRepo = workflowRepo;
        this.moduleRepo = moduleRepo;
        this.contentRepo = contentRepo;
    }

    @Override
    public List<Workflow> getWorkflows() {
        return this.workflowRepo.findAll().stream()
                .sorted(Comparator.comparing(Workflow::getCreatedTime, Comparator.reverseOrder()))
                .toList();
    }

    @Override
    public Workflow createWorkflow(String name, Integer legalId, Integer contractId, Integer reasonId,
                                   String createdBy) {
        Optional<Workflow> dupFlow = workflowRepo.findWorkflow(legalId, contractId, reasonId);
        if (dupFlow.isPresent()) {
            throw new DuplicateKeyException("");
        }
        Workflow newFlow = new Workflow();
        newFlow.setName(name);
        newFlow.setCreatedBy(createdBy);
        newFlow.setCreatedTime(new Timestamp(System.currentTimeMillis()));
        contentRepo.findById(legalId).ifPresent(newFlow::setLegalEntity);
        contentRepo.findById(contractId).ifPresent(newFlow::setContractType);
        contentRepo.findById(reasonId).ifPresent(newFlow::setLeavingReason);
        return workflowRepo.saveAndFlush(newFlow);
    }

    @Override
    public void cloneModules(Integer sourceWorkflowId, Workflow targetWorkflow) {
        Optional<Workflow> source = workflowRepo.findById(sourceWorkflowId);
        if (source.isEmpty()) {
            throw new IllegalArgumentException();
        }
        targetWorkflow.setModuleList(new ArrayList<>(source.get().getModuleList()));
        workflowRepo.saveAndFlush(targetWorkflow);
    }

    @Override
    public Optional<Workflow> getWorkflowById(Integer workflowId) {
        return this.workflowRepo.findById(workflowId);
    }

    @Override
    public void updateModuleStatus(Workflow workflow, WorkflowDetails details) {
        List<ModuleInfo> allModules = this.moduleRepo.findByConfigurableAndGroupOrderByOrder(true, workflow.getLegalEntity().getGroup());
        List<WorkflowGroup> groups = new ArrayList<>();
        for (ModuleInfo module : allModules) {
            WorkflowGroup group;
            Optional<WorkflowGroup> optGroup = groups.stream()
                    .filter(g -> g.getGroup().equalsIgnoreCase(module.getCategory())).findFirst();
            if (optGroup.isEmpty()) {
                WorkflowGroup newGroup = new WorkflowGroup();
                newGroup.setGroup(module.getCategory());
                groups.add(newGroup);
                group = newGroup;
            } else {
                group = optGroup.get();
            }
            WorkflowModule wm = new WorkflowModule();
            wm.setKey(module.getProcessId());
            wm.setName(module.getName());
            wm.setIncluded(workflow.getModuleList().stream().anyMatch(
                    mi -> mi.getProcessId().equalsIgnoreCase(module.getProcessId())));
            group.getModules().add(wm);
        }
        details.setGroups(groups);
    }

    @Override
    public void updateWorkflow(Workflow workflow, WorkflowDetails details) {
        List<ModuleInfo> moduleList = new ArrayList<>();
        List<WorkflowModule> includes = details.getGroups().stream()
                .map(WorkflowGroup::getModules)
                .flatMap(Collection::stream)
                .filter(WorkflowModule::getIncluded).toList();
        for (WorkflowModule wm : includes) {
            Optional<ModuleInfo> module = moduleRepo.findByProcessIdAndGroup(wm.getKey(), workflow.getLegalEntity().getGroup());
            module.ifPresent(moduleList::add);
        }
        workflow.setModuleList(moduleList);
        workflowRepo.saveAndFlush(workflow);
    }
}
