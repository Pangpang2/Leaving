package com.ericsson.leaving.api.services.impl;

import com.ericsson.leaving.api.models.enums.RetireSourceStateEnum;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.RequestInfo;
import com.ericsson.leaving.api.models.jpa.retirement.RetireExecution;
import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import com.ericsson.leaving.api.models.jpa.retirement.RetireWorkflow;
import com.ericsson.leaving.api.models.jpa.retirement.RetireWorkflowDef;
import com.ericsson.leaving.api.models.retire.RetireItemCreateBean;
import com.ericsson.leaving.api.security.JwtFilter;
import com.ericsson.leaving.api.services.ContentService;
import com.ericsson.leaving.api.services.RetireItemService;
import com.ericsson.leaving.api.services.RetireNoticeService;
import com.ericsson.leaving.api.services.RetirementTriggerService;
import com.ericsson.leaving.api.services.repo.RequestRepository;
import com.ericsson.leaving.api.services.repo.RetireItemRepository;
import com.ericsson.leaving.api.services.repo.RetireExecutionRepository;
import com.ericsson.leaving.api.services.repo.RetireSourceRepository;
import com.ericsson.leaving.api.services.repo.RetireWorkflowDefRepository;
import com.ericsson.leaving.api.services.utils.LeaveTrigger;

import org.activiti.api.process.model.ProcessInstance;
import org.activiti.api.process.model.builders.ProcessPayloadBuilder;
import org.activiti.api.process.model.payloads.DeleteProcessPayload;
import org.activiti.api.process.runtime.ProcessRuntime;
import org.activiti.api.runtime.shared.NotFoundException;
import org.activiti.api.task.model.Task;
import org.activiti.api.task.model.builders.TaskPayloadBuilder;
import org.activiti.api.task.runtime.TaskAdminRuntime;
import org.activiti.engine.ManagementService;
import org.activiti.engine.impl.persistence.entity.CommentEntity;
import org.activiti.engine.task.Event;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class RetirementTriggerServiceImpl implements RetirementTriggerService {
    private static final Logger logger = LoggerFactory.getLogger(RetirementTriggerServiceImpl.class);

    private static final String BOT_NAME = "RetireBot";
    // The correction mail reuses the audience the RetirementDateConfirm notice rules configure, but reads its
    // body from its own LA_CONTENT_LONG template and carries its own subject: a step's own template announces
    // the step, this one announces an admin override of the date the step recorded.
    private static final String DATE_CORRECTION_NOTICE_KEY = "retireDateCorrection";
    private static final String DATE_CORRECTION_NOTICE_SUBJECT = "Actual retirement date corrected";
    private static final String FESCO_CORRECTION_NOTICE_KEY = "retireFescoCorrection";
    private static final String FESCO_CORRECTION_NOTICE_SUBJECT = "Fesco review decision corrected";
    // The lead-day window is counted in calendar days, so "today" must not depend on wherever the JVM happens to run
    // (dev machine and the deployed container sit on different zones). Nothing else in this project pins a zone,
    // because nothing else compares dates; retirement business days are Chinese ones.
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final RetireSourceRepository retireSourceRepository;
    private final RetireItemRepository retireItemRepository;
    private final RetireWorkflowDefRepository retireWorkflowDefRepository;
    private final RetireExecutionRepository retireExecutionRepository;
    private final RequestRepository requestRepository;
    private final ContentService contentService;
    private final RetireItemService itemService;
    private final RetireNoticeService noticeService;
    private final ProcessRuntime processRuntime;
    private final TaskAdminRuntime taskAdminRuntime;
    private final ManagementService managementService;
    private final JwtFilter filter;
    private final LeaveTrigger leaveTrigger;

    public RetirementTriggerServiceImpl(RetireSourceRepository retireSourceRepository,
                                        RetireItemRepository retireItemRepository,
                                        RetireWorkflowDefRepository retireWorkflowDefRepository,
                                        RetireExecutionRepository retireExecutionRepository,
                                        RequestRepository requestRepository,
                                        ContentService contentService,
                                        RetireItemService itemService,
                                        RetireNoticeService noticeService,
                                        ProcessRuntime processRuntime,
                                        TaskAdminRuntime taskAdminRuntime,
                                        ManagementService managementService,
                                        JwtFilter filter,
                                        LeaveTrigger leaveTrigger) {
        this.retireSourceRepository = retireSourceRepository;
        this.retireItemRepository = retireItemRepository;
        this.retireWorkflowDefRepository = retireWorkflowDefRepository;
        this.retireExecutionRepository = retireExecutionRepository;
        this.requestRepository = requestRepository;
        this.contentService = contentService;
        this.itemService = itemService;
        this.noticeService = noticeService;
        this.processRuntime = processRuntime;
        this.taskAdminRuntime = taskAdminRuntime;
        this.managementService = managementService;
        this.filter = filter;
        this.leaveTrigger = leaveTrigger;
    }

    @Override
    public List<RetireSource> getQueuedSources() {
        return retireSourceRepository.findBySourceState(RetireSourceStateEnum.QUEUED);
    }

    @Override
    public List<RetireItem> getActiveItems() {
        return retireItemRepository.findActiveWithActualRetireDate();
    }

    // Entry point for the admin "Generate" action on the item page: re-runs the leave-request
    // generation for an item whose automatic generation failed. Same bot-identity contract as
    // advanceItem; rejections throw with a reason the UI shows verbatim.
    @Override
    public String generateLeavingRequest(Integer itemId) {
        RetireItem item = retireItemRepository.findById(itemId)
                .orElseThrow(() -> new RuntimeException("Unknown retirement item: " + itemId));
        if (item.getLeaveRequest() != null) {
            throw new RuntimeException("Retirement item already has a leaving request: " + itemId);
        }
        if (item.getActualRetireDate() == null) {
            throw new RuntimeException("Retirement item has no actual retire date to become the last working date: "
                    + itemId);
        }
        SecurityContext caller = SecurityContextHolder.getContext();
        try {
            filter.signInActiviti(BOT_NAME);
            leaveTrigger.generateLeavingRequest(item);
        } finally {
            SecurityContextHolder.setContext(caller);
        }
        logger.info("Leaving request generated for retirement item {}.", itemId);
        return item.getSource().getEmployee().getCropId();
    }

    @Override
    public boolean triggerSource(RetireSource source) {
        filter.signInActiviti(BOT_NAME);
        if (source.getSourceState() != RetireSourceStateEnum.QUEUED) {
            logger.info("Retirement source id={} is not queued, skip scanning.", source.getId());
            return false;
        }
        if (!withinLeadDays(source)) {
            logger.info("Retirement source id={} is not within the lead-day window yet, skip scanning.", source.getId());
            return false;
        }
        trigger(source);
        // trigger() skips silently when employee/group/definition is missing, so report the actual outcome
        return source.getSourceState() == RetireSourceStateEnum.TRIGGERED;
    }

    private boolean withinLeadDays(RetireSource source) {
        RetireWorkflow workflow = source.getWorkflow();
        if (workflow == null || workflow.getItemLeadDays() == null || source.getLegalRetireDate() == null) {
            return false;
        }
        long daysRemaining = ChronoUnit.DAYS.between(LocalDate.now(BUSINESS_ZONE), source.getLegalRetireDate().toLocalDate());
        return daysRemaining <= workflow.getItemLeadDays();
    }

    // Persist the milestone (item) and mark the source triggered.
    // Notification is a follow-up side-effect and cannot roll this back.
    private void trigger(RetireSource source) {
        if (source.getEmployee() == null) {
            logger.warn("Retirement source id={} has no linked employee, skipping.", source.getId());
            return;
        }
        // One live item per employee: the source stays queued so a later scan can trigger it once the
        // blocking item is cancelled.
        if (retireItemRepository.countLiveByEmployeeCropId(source.getEmployee().getCropId()) > 0) {
            logger.warn("Employee {} already has a retirement item in progress or completed, skipping source id={}.",
                    source.getEmployee().getCropId(), source.getId());
            return;
        }
        RetireWorkflow workflow = source.getWorkflow();
        RegionGroup group = workflow.getGroup();
        if (group == null) {
            logger.warn("Retirement workflow {} has no group, skipping source id={}.",
                    workflow.getId(), source.getId());
            return;
        }
        Optional<RetireWorkflowDef> defOpt = retireWorkflowDefRepository
                .findByWorkflowAndLeadDays(workflow, workflow.getItemLeadDays());
        if (defOpt.isEmpty()) {
            logger.warn("No retirement workflow definition for workflow {} at lead days {}, skipping source id={}.",
                    workflow.getId(), workflow.getItemLeadDays(), source.getId());
            return;
        }
        RetireWorkflowDef def = defOpt.get();

        Timestamp now = new Timestamp(System.currentTimeMillis());
        RetireItem item = new RetireItem();
        item.setSource(source);
        item.setCurrentState(def);
        item.setCompleted(false);
        item.setCreateTime(now);
        item.setCreatedBy(BOT_NAME);
        item.setLastModifiedTime(now);
        item.setLastModifiedBy(BOT_NAME);
        retireItemRepository.saveAndFlush(item);

        source.setSourceState(RetireSourceStateEnum.TRIGGERED);
        source.setLastModifiedBy(BOT_NAME);
        source.setLastModifiedTime(now);
        retireSourceRepository.saveAndFlush(source);

        // One execution record per triggered item; notice logs hang off it (LA_RETIRE_NOTICE_LOGS.execId NOT NULL).
        startStep(item, def, group);
    }

    // Entry point for a user request: the item is reached through the process instance whose task was
    // just completed. advanceItem(RetireItem) signs in as the bot, because starting a process needs an
    // Activiti identity, so the caller's own security context is put back afterwards — the request
    // thread must not carry the bot identity past this call.
    @Override
    public boolean advanceItem(String instanceId) {
        Optional<RetireItem> item = itemService.findRequestByInstanceId(instanceId);
        if (item.isEmpty()) {
            logger.warn("No retirement item found for process instance {}, nothing to advance.", instanceId);
            return false;
        }
        SecurityContext caller = SecurityContextHolder.getContext();
        try {
            return advanceItem(item.get());
        } finally {
            SecurityContextHolder.setContext(caller);
        }
    }

    // Entry point for a user request that names the item by id. Same bot-identity contract as
    // advanceItem(String): the caller's security context is restored afterwards.
    @Override
    public boolean advanceItem(Integer itemId) {
        Optional<RetireItem> item = itemService.getRequestById(itemId);
        if (item.isEmpty()) {
            logger.warn("No retirement item found for id {}, nothing to advance.", itemId);
            return false;
        }
        SecurityContext caller = SecurityContextHolder.getContext();
        try {
            return advanceItem(item.get());
        } finally {
            SecurityContextHolder.setContext(caller);
        }
    }

    // Entry point for an admin creating a milestone by hand rather than waiting for the bot to scan a
    // queued source into its lead-day window. Same bot-identity contract as advanceItem(String): starting
    // a process needs an Activiti identity, so the caller's security context is restored afterwards.
    // Returns the new item's id; every rejection throws with a reason the UI can show verbatim.
    @Override
    public String createItem(String operator, List<RegionGroup> groups, RetireItemCreateBean bean) {
        RetireSource source = retireSourceRepository.findById(bean.getSourceId())
                .orElseThrow(() -> new RuntimeException("Unknown retirement source: " + bean.getSourceId()));
        if (source.getEmployee() == null) {
            throw new RuntimeException("Retirement source has no linked employee: " + bean.getSourceId());
        }
        RetireWorkflow workflow = source.getWorkflow();
        if (workflow == null) {
            throw new RuntimeException("Retirement source has no workflow: " + bean.getSourceId());
        }
        RegionGroup group = workflow.getGroup();
        if (!containsGroup(groups, group)) {
            throw new RuntimeException("Retirement source doesn't belong to your region groups: " + bean.getSourceId());
        }
        if (source.getSourceState() == RetireSourceStateEnum.CANCELLED) {
            throw new RuntimeException("Cancelled retirement source cannot be triggered: " + bean.getSourceId());
        }
        // One live item per employee, whichever source it came from: a Cancelled record never blocks.
        if (retireItemRepository.countLiveByEmployeeCropId(source.getEmployee().getCropId()) > 0) {
            throw new RuntimeException("Employee " + source.getEmployee().getCropId()
                    + " already has a retirement item in progress or completed: " + bean.getSourceId());
        }
        List<RetireWorkflowDef> defs = retireWorkflowDefRepository.findByWorkflowOrderByLeadDaysDescAscById(workflow);
        if (defs.isEmpty()) {
            throw new RuntimeException("Cannot find retirement workflow definition for source: " + bean.getSourceId());
        }
        Date actualRetireDate = bean.getActualRetireDate();
        if (actualRetireDate != null) {
            validateActualRetireDate(source, actualRetireDate);
        }
        // The first stage is RetirementDateConfirm, whose only job is to settle the retirement date. An
        // admin who supplied one has already done that, so the item starts at the following stage instead.
        RetireWorkflowDef startDef = (actualRetireDate != null && defs.size() > 1) ? defs.get(1) : defs.get(0);

        Timestamp now = new Timestamp(System.currentTimeMillis());
        RetireItem item = new RetireItem();
        item.setSource(source);
        item.setCurrentState(startDef);
        item.setActualRetireDate(actualRetireDate);
        item.setCompleted(false);
        item.setCreateTime(now);
        item.setCreatedBy(operator);
        item.setLastModifiedTime(now);
        item.setLastModifiedBy(operator);

        SecurityContext caller = SecurityContextHolder.getContext();
        try {
            filter.signInActiviti(BOT_NAME);
            retireItemRepository.saveAndFlush(item);
            // A source still waiting for the bot is now in flight; an already-triggered one is left alone.
            if (source.getSourceState() == RetireSourceStateEnum.QUEUED) {
                source.setSourceState(RetireSourceStateEnum.TRIGGERED);
                source.setLastModifiedBy(operator);
                source.setLastModifiedTime(now);
                retireSourceRepository.saveAndFlush(source);
            }
            startStep(item, startDef, group);
        } finally {
            SecurityContextHolder.setContext(caller);
        }

        logger.info("[{}] retirement item {} created for source {}.", operator, item.getId(), source.getId());
        return String.valueOf(item.getId());
    }

    // Entry point for an admin withdrawing a milestone. The item is closed with a void reason, which is
    // what RetireItem.toItemBrief renders as "Cancelled", so no schema change is needed; every process
    // still running under it is then deleted so no approval task outlives the item.
    //
    // The parent source is deliberately left alone — cancelling a source stays a separate action on the
    // sources page, and an admin withdrawing one milestone may well want the source to stay queued.
    @Override
    public String cancelItem(String operator, List<RegionGroup> groups, Integer itemId, String reason) {
        RetireItem item = retireItemRepository.findById(itemId)
                .orElseThrow(() -> new RuntimeException("Unknown retirement item: " + itemId));
        RetireSource source = item.getSource();
        if (source == null || source.getEmployee() == null) {
            throw new RuntimeException("Retirement item has no linked source or employee: " + itemId);
        }
        RetireWorkflow workflow = source.getWorkflow();
        if (!containsGroup(groups, workflow == null ? null : workflow.getGroup())) {
            throw new RuntimeException("Retirement item doesn't belong to your region groups: " + itemId);
        }
        if (Boolean.TRUE.equals(item.getCompleted())) {
            throw new RuntimeException("Retirement item is already closed: " + itemId);
        }

        Timestamp now = new Timestamp(System.currentTimeMillis());
        item.setCompleted(true);
        item.setVoidReason(reason);
        item.setLastModifiedTime(now);
        item.setLastModifiedBy(operator);
        retireItemRepository.saveAndFlush(item);

        // Deleting a process needs an Activiti identity; the caller's context is put back afterwards.
        SecurityContext caller = SecurityContextHolder.getContext();
        try {
            filter.signInActiviti(BOT_NAME);
            deleteRunningProcesses(item, operator);
        } finally {
            SecurityContextHolder.setContext(caller);
        }

        logger.info("[{}] retirement item {} cancelled.", operator, itemId);
        return source.getEmployee().getCropId();
    }

    // Each delete is isolated: an instance that already finished, or one started under a foreign
    // identity, must not fail the whole cancellation — the item is already marked cancelled and the
    // remaining processes still need clearing. Mirrors RequestServiceImpl.cancelRequest.
    private void deleteRunningProcesses(RetireItem item, String operator) {
        List<RetireExecution> executions = item.getExecutions();
        if (executions == null) {
            return;
        }
        for (RetireExecution execution : executions) {
            String instanceId = execution.getInstanceId();
            if (StringUtils.isBlank(instanceId)) {
                // a stage whose definition needs no process: triggerDefinitionProcess returned null
                continue;
            }
            try {
                DeleteProcessPayload payload = ProcessPayloadBuilder.delete(instanceId);
                payload.setReason("Retirement item cancelled by " + operator);
                processRuntime.delete(payload);
            } catch (Exception e) {
                logger.warn("Cannot delete process instance {} of retirement item {}.", instanceId, item.getId(), e);
            }
        }
    }

    // Entry point for an admin acting on behalf of the manager or a support team. The ordinary task
    // lookup (taskRuntime) filters by candidate visibility, which an admin does not have for tasks
    // assigned to ${manager} or to a RETIRE_* candidate group, so the task is resolved through the
    // admin runtime instead. The app-level checks below are the real gate: Activiti's own admin role
    // is granted to every human user by JwtFilter, and method security is not enabled.
    @Override
    public Task prepareAdminCompletion(String operator, List<RegionGroup> groups, String taskId) {
        Task task;
        try {
            task = taskAdminRuntime.task(taskId);
        } catch (NotFoundException e) {
            throw new RuntimeException("Unknown task: " + taskId);
        }
        String processDefinitionId = task.getProcessDefinitionId();
        if (processDefinitionId == null || !processDefinitionId.startsWith("Retirement")) {
            throw new RuntimeException("Task " + taskId + " does not belong to a retirement workflow");
        }
        RetireItem item = itemService.findRequestByInstanceId(task.getProcessInstanceId())
                .orElseThrow(() -> new RuntimeException(
                        "Task " + taskId + " has no retirement item behind it"));
        RetireWorkflow workflow = item.getSource() == null ? null : item.getSource().getWorkflow();
        if (!containsGroup(groups, workflow == null ? null : workflow.getGroup())) {
            throw new RuntimeException("Retirement item doesn't belong to your region groups: " + item.getId());
        }
        if (StringUtils.isBlank(task.getAssignee())) {
            // claiming under the operator's name records the admin as the assignee in the task history;
            // a task already assigned to somebody else (the manager's) is completed as-is and the
            // on-behalf comment carries the attribution
            task = taskAdminRuntime.claim(TaskPayloadBuilder.claim()
                    .withTaskId(taskId)
                    .withAssignee(operator)
                    .build());
        }
        return task;
    }

    // Entry point for an admin overriding the actual retirement date once one has been submitted —
    // including while the confirmation step's approval task is still pending. Before any date exists
    // the pending task is the only write path (an admin completes it on the manager's behalf instead),
    // so the two cannot race. The confirmation process gates only on the approval response and never
    // reads the date variable, and later milestones are started fresh from the item, so correcting the
    // item is enough; historic process variables deliberately keep the original value: RetireItem is
    // the source of truth and Activiti history is the audit of what actually happened.
    @Override
    public String correctActualDate(String operator, List<RegionGroup> groups, Integer itemId,
                                    Date actualRetireDate) {
        RetireItem item = loadItemForCorrection(groups, itemId);
        if (actualRetireDate == null) {
            throw new RuntimeException("No actual retire date supplied: " + itemId);
        }
        RetireSource source = item.getSource();
        validateActualRetireDate(source, actualRetireDate);

        RetireWorkflowDef def = findDefByProcessId(source.getWorkflow(), "RetirementDateConfirm");
        Optional<RetireExecution> confirmExec = retireExecutionRepository.findByItemAndWorkflowDef(item, def);
        Date previous = item.getActualRetireDate();
        if (previous == null) {
            // nothing submitted to override yet: while the step runs its pending task is the write
            // path, and a step that never ran has no date to correct either
            throw new RuntimeException(confirmExec.isPresent()
                    ? "No actual retire date has been submitted yet, complete the pending task on behalf instead: " + itemId
                    : "The date confirmation step has not run yet, complete its task instead: " + itemId);
        }
        Timestamp now = new Timestamp(System.currentTimeMillis());
        item.setActualRetireDate(actualRetireDate);
        item.setLastModifiedTime(now);
        item.setLastModifiedBy(operator);
        retireItemRepository.saveAndFlush(item);

        // the leaving request's last working date is derived from the actual retire date
        RequestInfo leaving = item.getLeaveRequest();
        if (leaving != null) {
            leaving.setLastWorkingDate(actualRetireDate);
            requestRepository.saveAndFlush(leaving);
        }

        // The audit trail rides the comment list of the confirmation step, and the related persons get an
        // informational correction mail resolved from the same notice rules. An item triggered with an
        // admin-supplied date skipped that step, so there is no instance to comment on and no audience to
        // address. The mail is best-effort: a delivery failure must not roll back the recorded correction.
        confirmExec.ifPresent(execution -> {
            addCorrectionComment(operator, execution.getInstanceId(),
                    "Actual retire date corrected from " + previous + " to " + actualRetireDate
                            + " by admin " + operator);
            try {
                noticeService.sendCorrectionNotice(item, def, source.getWorkflow().getGroup(), execution,
                        DATE_CORRECTION_NOTICE_KEY, DATE_CORRECTION_NOTICE_SUBJECT);
            } catch (Exception e) {
                logger.error("Corrected the actual retire date of item {} but the correction notice failed.",
                        itemId, e);
            }
        });

        // an earlier date can make later milestones due right away; a later one simply pushes them out.
        // Steps started here fire their notice rules through the ordinary startStep path.
        SecurityContext caller = SecurityContextHolder.getContext();
        try {
            advanceItem(item);
        } finally {
            SecurityContextHolder.setContext(caller);
        }

        logger.info("[{}] actual retire date of retirement item {} corrected from {} to {}.",
                operator, itemId, previous, actualRetireDate);
        return source.getEmployee().getCropId();
    }

    // Entry point for an admin amending the recorded Fesco review decision. The review process ends
    // whichever way the team decided, so the decision lives on the item and correcting it is a record
    // change plus an audit comment on the review step - no state machine side-effects. The related
    // persons are notified by mail the same way the date correction notifies them.
    @Override
    public String correctFescoResult(String operator, List<RegionGroup> groups, Integer itemId,
                                     String result, String comment) {
        RetireItem item = loadItemForCorrection(groups, itemId);
        String normalized = result == null ? "" : result.trim().toLowerCase(java.util.Locale.ENGLISH);
        if (!"approve".equals(normalized) && !"reject".equals(normalized)) {
            throw new RuntimeException("Fesco review result must be approve or reject: " + result);
        }

        RetireWorkflowDef def = findDefByProcessId(item.getSource().getWorkflow(), "RetirementReviewCBC");
        RetireExecution execution = retireExecutionRepository.findByItemAndWorkflowDef(item, def)
                .orElseThrow(() -> new RuntimeException(
                        "The Fesco review step has not run yet: " + itemId));
        // The decision only exists once the review ends (it ends whichever way the team decided). While
        // the task is still open there is nothing recorded to amend — the team, or an admin on their
        // behalf, decides through the task itself.
        if (!itemService.isProcessFinished(execution.getInstanceId())) {
            throw new RuntimeException(
                    "The Fesco review is still running, decide its task instead: " + itemId);
        }

        String previous = item.getFescoReviewResult();
        item.setFescoReviewResult(normalized);
        item.setLastModifiedTime(new Timestamp(System.currentTimeMillis()));
        item.setLastModifiedBy(operator);
        retireItemRepository.saveAndFlush(item);

        addCorrectionComment(operator, execution.getInstanceId(),
                "Fesco review result corrected from " + (previous == null ? "unset" : previous)
                        + " to " + normalized + " by admin " + operator
                        + (StringUtils.isBlank(comment) ? "" : ". Reason: " + comment));

        // Same approach as the date correction: the related persons are the audience the review step's
        // notice rules configure, the body comes from its own template, and the mail is best-effort —
        // a delivery failure must not roll back the recorded correction.
        try {
            noticeService.sendCorrectionNotice(item, def, item.getSource().getWorkflow().getGroup(), execution,
                    FESCO_CORRECTION_NOTICE_KEY, FESCO_CORRECTION_NOTICE_SUBJECT);
        } catch (Exception e) {
            logger.error("Corrected the Fesco review result of item {} but the correction notice failed.",
                    itemId, e);
        }

        logger.info("[{}] Fesco review result of retirement item {} corrected from {} to {}.",
                operator, itemId, previous, normalized);
        return item.getSource().getEmployee().getCropId();
    }

    // Shared head of the admin correction actions: load, region-group scope, and refuse cancelled items.
    private RetireItem loadItemForCorrection(List<RegionGroup> groups, Integer itemId) {
        RetireItem item = retireItemRepository.findById(itemId)
                .orElseThrow(() -> new RuntimeException("Unknown retirement item: " + itemId));
        RetireSource source = item.getSource();
        if (source == null || source.getEmployee() == null) {
            throw new RuntimeException("Retirement item has no linked source or employee: " + itemId);
        }
        RetireWorkflow workflow = source.getWorkflow();
        if (!containsGroup(groups, workflow == null ? null : workflow.getGroup())) {
            throw new RuntimeException("Retirement item doesn't belong to your region groups: " + itemId);
        }
        if (StringUtils.isNotBlank(item.getVoidReason())) {
            throw new RuntimeException("Retirement item is cancelled: " + itemId);
        }
        return item;
    }

    // The corrections stick to the workflow definition that carries the module, which is what ties an
    // override to the step that owns the value.
    private RetireWorkflowDef findDefByProcessId(RetireWorkflow workflow, String processId) {
        return retireWorkflowDefRepository.findByWorkflowOrderByLeadDaysDescAscById(workflow).stream()
                .filter(def -> def.getModule() != null
                        && processId.equalsIgnoreCase(def.getModule().getProcessId()))
                .findFirst()
                .orElseThrow(() -> new RuntimeException(
                        "Workflow has no " + processId + " step: " + workflow.getId()));
    }

    // taskService.addComment requires a live execution, which a correction never has (the corrected step
    // is finished by definition), so the comment row is inserted directly - the same record AddCommentCmd
    // would write, and getProcessInstanceComments reads it back into the timeline. Failing to write the
    // audit comment must not roll back the correction itself.
    private void addCorrectionComment(String operator, String instanceId, String message) {
        if (StringUtils.isBlank(instanceId)) {
            return;
        }
        try {
            managementService.executeCommand(commandContext -> {
                CommentEntity comment = commandContext.getCommentEntityManager().create();
                comment.setUserId(operator);
                comment.setType(CommentEntity.TYPE_COMMENT);
                comment.setTime(commandContext.getProcessEngineConfiguration().getClock().getCurrentTime());
                comment.setProcessInstanceId(instanceId);
                comment.setAction(Event.ACTION_ADD_COMMENT);
                String eventMessage = message.replaceAll("\\s+", " ");
                comment.setMessage(eventMessage.length() > 163 ? eventMessage.substring(0, 160) + "..."
                        : eventMessage);
                comment.setFullMessage(message);
                commandContext.getCommentEntityManager().insert(comment);
                return comment;
            });
        } catch (Exception e) {
            logger.warn("Failed to record the correction comment on process instance {}.", instanceId, e);
        }
    }

    // The admin-supplied date must sit inside the window the source was created with, otherwise the
    // remaining lead-day maths and the notice schedule would be built on a date the record disallows.
    private void validateActualRetireDate(RetireSource source, Date actualRetireDate) {
        LocalDate actual = actualRetireDate.toLocalDate();
        if (source.getLegalRetireDate() != null && actual.isBefore(source.getLegalRetireDate().toLocalDate())) {
            throw new RuntimeException("Actual retire date cannot be earlier than the legal retire date: "
                    + source.getLegalRetireDate());
        }
        if (source.getLatestRetireDate() != null && actual.isAfter(source.getLatestRetireDate().toLocalDate())) {
            throw new RuntimeException("Actual retire date cannot be later than the latest retire date: "
                    + source.getLatestRetireDate());
        }
    }

    private boolean containsGroup(List<RegionGroup> groups, RegionGroup group) {
        return group != null && groups != null
                && groups.stream().anyMatch(g -> Objects.equals(g.getId(), group.getId()));
    }

    // One item per transaction: the caller owns the loop, so a failing item rolls back only itself.
    // Returns true when a milestone was triggered or the state machine advanced.
    //
    // A step that ran late can leave the milestones after it already due, so the item is worked on
    // until it runs out of due steps rather than stopping at the first transition and waiting for the
    // next bot run. Each pass either moves currentState strictly forward (ending at completed) or
    // starts a step and returns, so the loop is bounded by the workflow's step count.
    @Override
    public boolean advanceItem(RetireItem item) {
        filter.signInActiviti(BOT_NAME);
        RetireSource source = item.getSource();
        if (source == null || source.getEmployee() == null) {
            logger.warn("Retirement item id={} has no linked source or employee, skipping.", item.getId());
            return false;
        }
        RetireWorkflow workflow = source.getWorkflow();
        RegionGroup group = workflow.getGroup();
        if (group == null) {
            logger.warn("Retirement workflow {} has no group, skipping item id={}.",
                    workflow.getId(), item.getId());
            return false;
        }

        boolean acted = false;
        RetireWorkflowDef def = item.getCurrentState();
        while (def != null && !Boolean.TRUE.equals(item.getCompleted())) {
            if (retireExecutionRepository.findByItemAndWorkflowDef(item, def).isEmpty()) {
                // Nothing started for this state yet: start it, but only inside its lead-day window.
                if (!isDue(item, def)) {
                    break;
                }
                startStep(item, def, group);
                return true;
            }
            // The step is already running. Completing it is not date-gated — a finished step is
            // finished whatever the calendar says — and the next one still has to pass isDue itself.
            if (!itemService.checkItemStatus(item)) {
                break;
            }
            stampBotModification(item);
            acted = true;
            def = item.getCurrentState();
        }
        return acted;
    }

    // A milestone is due once today has come within its lead days of the actual retire date. Never due
    // when the actual date is still unconfirmed (RetirementDateConfirm sets it) or the def has no window.
    private boolean isDue(RetireItem item, RetireWorkflowDef def) {
        if (def == null || def.getLeadDays() == null || item.getActualRetireDate() == null) {
            return false;
        }
        long daysRemaining = ChronoUnit.DAYS.between(
                LocalDate.now(BUSINESS_ZONE), item.getActualRetireDate().toLocalDate());
        return daysRemaining <= def.getLeadDays();
    }

    // One execution record per triggered step; notice logs hang off it (LA_RETIRE_NOTICE_LOGS.execId NOT NULL).
    private void startStep(RetireItem item, RetireWorkflowDef def, RegionGroup group) {
        String instanceId = triggerDefinitionProcess(item, def);

        RetireExecution execution = new RetireExecution();
        execution.setItem(item);
        execution.setWorkflowDef(def);
        execution.setInstanceId(instanceId);
        retireExecutionRepository.saveAndFlush(execution);

        noticeService.applyNoticeRules(item, def, group, execution);
    }

    private void stampBotModification(RetireItem item) {
        item.setLastModifiedTime(new Timestamp(System.currentTimeMillis()));
        item.setLastModifiedBy(BOT_NAME);
        retireItemRepository.saveAndFlush(item);
    }

    private String triggerDefinitionProcess(RetireItem item, RetireWorkflowDef workflowDef) {
        if (workflowDef.getModule() == null) {
            // current definition doesn't require a module triggering
            return null;
        }

        String processId = workflowDef.getModule().getProcessId();
        String empCropId = item.getSource().getEmployee().getCropId();
        // variable map
        Map<String, Object> variables = new HashMap<>();
        variables.put("employeeId", item.getSource().getEmployee().getCropId());
        variables.put("employeeName", item.getSource().getEmployee().getCropName());
        variables.put("manager", item.getSource().getEmployee().getLineManagerCropId());
        variables.put("managerMail", noticeService.lineManagerMail(item.getSource()));
        variables.put("groupSuffix", workflowDef.getWorkflow().getGroup().getRoleSuffix().toUpperCase());
        // Support-team reminder address, resolved by the same local/global rule the notice audiences use. The
        // manager is reminded by a separate BPMN task on managerMail and is deliberately not part of this.
        variables.put("approverMail", noticeService.approverMail(item, workflowDef));
        variables.put("remindTimeCycle", workflowDef.getModule().getRemindTime());
        variables.put("remindNotice", contentService.getRetirementNotice(
            "retireApprovalReminder", item, workflowDef.getWorkflow().getGroup()));
        variables.put("rejectTemplate", contentService.getRetirementNotice(
            "retireRejectNotify", item, workflowDef.getWorkflow().getGroup()));
        if (processId.equalsIgnoreCase("RetirementCompletion")) {
            variables.put("employeeMail", item.getSource().getEmployee().getCropEmail());
            variables.put("congratsNotice", contentService.getRetirementNotice(
                "retireCompletion", item, workflowDef.getWorkflow().getGroup()));
        }
        try {
            ProcessInstance instance = processRuntime.start(ProcessPayloadBuilder
                    .start()
                    .withName("")
                    .withProcessDefinitionKey(processId)
                    .withVariables(variables)
                    .build());
            logger.info("Triggered process {} for {} retirement, instance ID is: {}", processId, empCropId, instance.getId());
            return instance.getId();
        } catch (Exception e) {
            logger.error("Failed to initiate process {} for {} retirement.", processId, empCropId, e);
            throw e;
        }
    }

}
