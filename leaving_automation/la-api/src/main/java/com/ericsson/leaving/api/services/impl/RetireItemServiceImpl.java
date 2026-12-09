package com.ericsson.leaving.api.services.impl;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Stream;

import org.activiti.api.process.model.ProcessInstance;
import org.activiti.api.runtime.shared.query.Page;
import org.activiti.api.runtime.shared.query.Pageable;
import org.activiti.api.task.model.Task;
import org.activiti.api.task.model.builders.TaskPayloadBuilder;
import org.activiti.api.task.runtime.TaskRuntime;
import org.activiti.api.runtime.shared.security.SecurityManager;
import org.activiti.engine.HistoryService;
import org.activiti.engine.TaskService;
import org.activiti.engine.history.HistoricProcessInstance;
import org.activiti.engine.history.HistoricVariableInstance;
import org.activiti.engine.task.Comment;
import org.activiti.engine.task.IdentityLink;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.ericsson.leaving.api.models.MailPayload;
import com.ericsson.leaving.api.models.RequestComment;
import com.ericsson.leaving.api.models.enums.MessageTypeEnum;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.RequestInfo;
import com.ericsson.leaving.api.models.jpa.retirement.*;
import com.ericsson.leaving.api.models.retire.RetireExecutionDetails;
import com.ericsson.leaving.api.models.retire.RetireItemDetails;
import com.ericsson.leaving.api.models.retire.RetireItemSearchBean;
import com.ericsson.leaving.api.models.retire.RetireNotification;
import com.ericsson.leaving.api.services.MemberService;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.RetireItemService;
import com.ericsson.leaving.api.services.RetireNoticeService;
import com.ericsson.leaving.api.services.repo.*;
import com.ericsson.leaving.api.services.utils.RoleUtil;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class RetireItemServiceImpl implements RetireItemService {
    private final Logger logger = LoggerFactory.getLogger(RetireItemServiceImpl.class);

    private final RetireItemRepository itemRepo;
    private final RetireExecutionRepository execRepo;
    private final RetireNoticeLogRepository noticeRepo;
    private final RetireNoticeRuleRepository ruleRepo;
    private final RetireModuleRepository moduleRepo;
    private final RetireModuleContactRepository contactRepo;
    private final RetireWorkflowDefRepository defRepo;
    private final RetireTeamRepository teamRepo;

    private final TaskRuntime taskRuntime;
    private final TaskService taskService;
    private final HistoryService historyService;
    private final MemberService memberService;
    private final RegionGroupService groupService;
    private final RetireNoticeService noticeService;
    private final SecurityManager securityManager;

    public RetireItemServiceImpl(RetireItemRepository itemRepo, RetireExecutionRepository execRepo,
                                 RetireNoticeLogRepository noticeRepo, RetireNoticeRuleRepository ruleRepo,
                                 RetireModuleRepository moduleRepo, RetireModuleContactRepository contactRepo,
                                 RetireWorkflowDefRepository defRepo, RetireTeamRepository teamRepo,
                                 HistoryService historyService,
                                 TaskRuntime taskRuntime, TaskService taskService,
                                 MemberService memberService, RegionGroupService groupService,
                                 RetireNoticeService noticeService,
                                 SecurityManager securityManager) {
        this.itemRepo = itemRepo;
        this.execRepo = execRepo;
        this.noticeRepo = noticeRepo;
        this.ruleRepo = ruleRepo;
        this.moduleRepo = moduleRepo;
        this.contactRepo = contactRepo;
        this.defRepo = defRepo;
        this.teamRepo = teamRepo;

        this.taskRuntime = taskRuntime;
        this.taskService = taskService;
        this.historyService = historyService;

        this.memberService = memberService;
        this.groupService = groupService;
        this.noticeService = noticeService;
        this.securityManager = securityManager;
    }

    @Override
    public Optional<RetireItem> getRequestById(Integer itemId) {
        return itemRepo.findById(itemId);
    }

    @Override
    public Optional<RetireItem> getLatestRequest(String cropId, Boolean activeOnly) {
        List<RetireItem> requests = itemRepo.findBySourceEmployeeCropIdOrderByCreateTimeDesc(cropId);
        if (requests.isEmpty()) {
            return Optional.empty();
        } else {
            if (activeOnly) {
                return requests.stream()
                    .filter(r -> !r.getCompleted())
                    .findFirst();
            } else {
                return Optional.of(requests.get(0));
            }
        }
    }

    @Override
    public List<RetireItem> getRequests(String curUser, RetireItemSearchBean bean, List<Task> tasks) {
        logger.debug("start");
        Stream<RetireItem> requests;
        logger.debug("fetch all");

        // filter by request status; an absent flag means active only, which is what both callers default to
        if (!Boolean.FALSE.equals(bean.getActiveOnly())) {
            requests = itemRepo.findByCompleted(false).stream();
        } else {
            requests = itemRepo.findAll().stream();
        }
        logger.debug("status filter");

        requests = filterByUserRole(requests, curUser, bean, tasks);
        logger.debug("user role");
        requests = filterByEmployee(requests, bean);
        logger.debug("employee");
        requests = filterByConfig(requests, bean);
        logger.debug("config");

        requests = requests.sorted(Comparator.comparing(RetireItem::getTargetDate, Comparator.naturalOrder()));
        return requests.toList();
    }

    @Override
    public Integer getRequestHandleStatus(RetireItem request, String role, List<Task> tasks) {
        List<String> instances = request.getExecutions().stream()
            .filter(ri -> ri.getWorkflowDef().getModule() != null)
            .filter(ri -> RoleUtil.supportsRole(ri.getWorkflowDef().getModule().getSupportRoles(), ri.getWorkflowDef().getModule().getGroup(), role))
            .map(RetireExecution::getInstanceId).toList();
        int completed = 0;
        if (!instances.isEmpty()) {
            completed = historyService.createHistoricProcessInstanceQuery()
                .processInstanceIds(new HashSet<>(instances))
                .finished()
                .list().size();
        }
        if (tasks.stream().anyMatch(t -> instances.contains(t.getProcessInstanceId()))) {
            return 0;  // awaiting approval
        } else if (completed == instances.size()) {
            return 1;  // approved
        } else {
            return 2;  // in progress
        }
    }

    @Override
    public List<Task> getAssignedTasks(String assignee) {
        List<String> groups = securityManager.getAuthenticatedUserGroups();
        logger.info("Requesting tasks that are available to {} as {}", assignee, groups);
        
        List<Task> tasks = new ArrayList<>();
        List<String> moduleIds = moduleRepo.findAll().stream()
            .map(RetireModule::getProcessId).toList();

        int startIndex = 0;
        while (true) {
            Page<Task> current = taskRuntime.tasks(Pageable.of(startIndex, 20));
            if (current.getContent().isEmpty()) {
                break;
            }
            for (Task task : current.getContent()) {
                String defId = task.getProcessDefinitionId();
                int idx = defId.indexOf(":");
                if (idx > 0) {
                    defId = defId.substring(0, idx);
                }
                if (moduleIds.contains(defId)) {
                    tasks.add(task);
                }
            }
            startIndex += 20;
        }
        return tasks;
    }

    @Override
    public void fillExecutionDetails(RetireItem request, RetireItemDetails bean, String role) {
        List<RetireWorkflowDef> defs = defRepo.findByWorkflowOrderByLeadDaysDescAscById(
            request.getSource().getWorkflow());
        for (RetireWorkflowDef step : defs) {
            RetireExecutionDetails execDetail = new RetireExecutionDetails();
            execDetail.setLeadDays(step.getLeadDays());

            if (step.getModule() != null) {
                execDetail.setModule(step.getModule().getProcessId());
            }
            
            Optional<RetireExecution> exec = execRepo.findByItemAndWorkflowDef(request, step);
            if (exec.isPresent()) {
                if (exec.get().getInstanceId() != null) {
                    // need to check activiti status
                    String instanceId = exec.get().getInstanceId();
                    // get instance status
                    execDetail.setStatus(getInstanceStatus(instanceId));
                    // get process variables
                    execDetail.setParams(getProcessVariables(instanceId));
                    // get comments
                    List<RequestComment> comments = new ArrayList<>();
                    for (Comment comment : taskService.getProcessInstanceComments(instanceId)) {
                        if (comment.getFullMessage() == null) {
                            continue;
                        }
                        RequestComment rc = new RequestComment();
                        rc.setSender(comment.getUserId());
                        rc.setContent(comment.getFullMessage());
                        rc.setDate(comment.getTime());
                        comments.add(rc);
                    }
                    comments.sort(Comparator.comparing(RequestComment::getDate));
                    execDetail.setComments(comments);
                    // find all tasks of the instance with the raw engine query: it feeds the
                    // pending-owner list for every viewer, and it is the admin's view of the pending
                    // task — taskRuntime.tasks() force-applies a candidate-visibility filter that an
                    // admin lacks for tasks assigned to the manager or a support team
                    List<org.activiti.engine.task.Task> allTasks = taskService.createTaskQuery().processInstanceId(instanceId).list();
                    if (role != null && RoleUtil.isAdminFamily(RoleUtil.stripModulePrefix(role))) {
                        if (!allTasks.isEmpty()) {
                            org.activiti.engine.task.Task firstMatch = allTasks.get(0);
                            execDetail.setAssignedTaskId(firstMatch.getId());
                            execDetail.setSupportiveTask(firstMatch.getName().startsWith("Support:"));
                        }
                    } else {
                        // managers and support teams only see a task they are assigned to or a candidate of
                        Page<Task> tasks = taskRuntime.tasks(Pageable.of(0, 5),
                                                             TaskPayloadBuilder.tasks().withProcessInstanceId(instanceId).build());
                        if (!tasks.getContent().isEmpty()) {
                            Task firstMatch = tasks.getContent().get(0);
                            execDetail.setAssignedTaskId(firstMatch.getId());
                            execDetail.setSupportiveTask(firstMatch.getName().startsWith("Support:"));
                        }
                    }
                    // find all task owners
                    List<String> pending = new ArrayList<>();
                    for (org.activiti.engine.task.Task task : allTasks) {
                        if (task.getAssignee() != null) {
                            pending.add(task.getAssignee());
                        } else {
                            pending.addAll(taskService.getIdentityLinksForTask(task.getId())
                                           .stream().map(IdentityLink::getGroupId).toList());
                        }
                    }
                    execDetail.setPending(String.join(", ", pending));
                } else {
                    // pure notification steps
                    execDetail.setStatus("COMPLETED");
                }

                // collect notification logs
                List<RetireNoticeLog> noticeLogs = noticeRepo.findByExecution(exec.get());
                for (RetireNoticeLog log : noticeLogs) {
                    RetireNotification rn = new RetireNotification();
                    rn.setSubject(log.getSubject());
                    rn.setTo(log.getTo());
                    rn.setCc(log.getCc());
                    rn.setError(log.getError());
                    rn.setSentTime(log.getSentTime());
                    execDetail.getNotifications().add(rn);
                }
            } else {
                execDetail.setStatus("NOT STARTED");
            }

            bean.getExecutions().add(execDetail);
        }

        bean.getExecutions().sort(Comparator.comparingInt(RetireExecutionDetails::getLeadDays).reversed());
    }

    @Override
    public List<LocalDate> getActualDateCandidates(RetireItem request) {
        int birthDay = request.getSource().getDateOfBirth().toLocalDate().getDayOfMonth();
        LocalDate start = request.getSource().getLegalRetireDate().toLocalDate();
        LocalDate end = request.getSource().getLatestRetireDate().toLocalDate();
        List<LocalDate> candidates = new ArrayList<>();

        YearMonth month = YearMonth.from(start);
        while(true) {
            LocalDate current = (month.lengthOfMonth() < birthDay) ? month.atEndOfMonth() : month.atDay(birthDay);
            if (current.isAfter(end)) {
                break;
            }
            if (current.isBefore(start)) {
                continue;
            }
            candidates.add(current);
            month = month.plusMonths(1);
        }

        return candidates;
    }

    @Override
    public Optional<RetireItem> findRequestByInstanceId(String instanceId) {
        Optional<RetireExecution> execution = execRepo.findByInstanceId(instanceId);
        if (execution.isPresent()) {
            RetireItem request = execution.get().getItem();
            return Optional.of(request);
        }
        return Optional.empty();
    }

    @Override
    public void setActualDate(String instanceId, LocalDate actualDate) {
        Optional<RetireItem> request = findRequestByInstanceId(instanceId);
        if (request.isPresent()) {
            request.get().setActualRetireDate(Date.valueOf(actualDate));
            itemRepo.saveAndFlush(request.get());
        }
    }

    // The Fesco review process ends whichever way the team decided, so the decision is recorded here
    // instead of in the process state. Values other than approve/reject (e.g. "pending") are ignored:
    // they leave the task open and the step is not decided yet.
    @Override
    public void setFescoReviewResult(String instanceId, String result) {
        if (result == null) {
            return;
        }
        String normalized = result.trim().toLowerCase(Locale.ENGLISH);
        if (!"approve".equals(normalized) && !"reject".equals(normalized)) {
            return;
        }
        Optional<RetireItem> request = findRequestByInstanceId(instanceId);
        if (request.isPresent()) {
            request.get().setFescoReviewResult(normalized);
            itemRepo.saveAndFlush(request.get());
        }
    }

    @Override
    public void setLeavingRequest(RetireItem request, RequestInfo leaving) {
        request.setLeaveRequest(leaving);
        itemRepo.saveAndFlush(request);
    }

    @Override
    public boolean checkItemStatus(String instanceId) {
        Optional<RetireItem> request = findRequestByInstanceId(instanceId);
        if (request.isPresent()) {
            return checkItemStatus(request.get());
        }
        return false;
    }

    @Override
    public boolean checkItemStatus(RetireItem request) {
        RetireWorkflowDef current = request.getCurrentState();
        Optional<RetireExecution> execution = execRepo.findByItemAndWorkflowDef(request, current);
        if (execution.isEmpty()) {
            return false;
        }
        List<RetireNoticeLog> logs = noticeRepo.findByExecution(execution.get());
        List<RetireNoticeRule> rules = ruleRepo.findByWorkflowDef(current);
        List<RetireNoticeRule> missing = missingNoticeRules(rules, logs);
        if (!missing.isEmpty() && !resendMissingNotices(request, current, execution.get(), missing)) {
            // still no notice log for at least one rule, so the notification side of the step is incomplete
            return false;
        }
        if (!isProcessFinished(execution.get().getInstanceId())) {
            return false;
        }

        // all check passed, move to the next step
        List<RetireWorkflowDef> steps = defRepo.findByWorkflowOrderByLeadDaysDescAscById(
            request.getSource().getWorkflow());
        Optional<RetireWorkflowDef> next = steps.stream()
            .filter(def -> (def.getLeadDays() <= current.getLeadDays() && def.getId() > current.getId()))
            .findFirst();
        if (next.isPresent()) {
            request.setCurrentState(next.get());
        } else {
            // reached the workflow end
            request.setCompleted(true);
        }
        itemRepo.saveAndFlush(request);
        return true;
    }

    // A rule that never produced a notice log - no recipient could be resolved when the step started, or the
    // rule was added to the workflow def afterwards - would otherwise hold the item in this state forever.
    // Re-sending leaves the notification side exactly as startStep left it, so the step may complete here.
    private boolean resendMissingNotices(RetireItem request, RetireWorkflowDef current,
                                         RetireExecution execution, List<RetireNoticeRule> missing) {
        RegionGroup group = Optional.ofNullable(request.getSource())
            .map(RetireSource::getWorkflow)
            .map(RetireWorkflow::getGroup)
            .orElse(null);
        if (group == null) {
            logger.warn("Retirement item id={} has no group on its workflow, cannot re-send the missing notices.",
                request.getId());
            return false;
        }
        logger.warn("Retirement item id={} has no notice log for template(s) {} on workflow def {}, re-sending.",
            request.getId(), missing.stream().map(RetireNoticeRule::getTemplateKey).toList(), current.getId());
        return noticeService.resendRules(request, group, execution, missing);
    }

    @Override
    public void recordNoticeDelivered(MailPayload payload, Boolean isFailed, Integer retryCount) {
        if (!MessageTypeEnum.RETIRE_NOTICE.equals(payload.getMessageType()) || payload.getMessageReference() == null) {
            return;
        }
        // bizRef format: <execId>:<templateKey>; correction notices append a :<timestamp> suffix so a
        // repeated correction is not dropped by the broker's deduplication — strip it for the log lookup
        String reference = payload.getMessageReference();
        int idx = reference.indexOf(':');
        if (idx <= 0) {
            return;
        }
        int end = reference.indexOf(':', idx + 1);
        String templateKey = (end > 0) ? reference.substring(idx + 1, end) : reference.substring(idx + 1);
        Integer execId = Integer.valueOf(reference.substring(0, idx));
        Optional<RetireNoticeLog> noticeLog = noticeRepo.findByExecutionIdAndTemplateKey(execId, templateKey);
        if (noticeLog.isPresent()) {
            noticeLog.get().setError(isFailed);
            noticeLog.get().setRetryCount(retryCount);
            if (!isFailed) {
                noticeLog.get().setSentTime(Timestamp.valueOf(LocalDateTime.now()));
            }
            noticeRepo.saveAndFlush(noticeLog.get());
        }
    }

    // History is the only reliable source for this: the runtime API refuses to read an instance whose remaining
    // tasks belong to somebody else, and that security failure is indistinguishable from a finished process.
    @Override
    public boolean isProcessFinished(String instanceId) {
        if (instanceId == null) {
            // notification-only step, no Activiti process to wait for
            return true;
        }
        HistoricProcessInstance instance = historyService.createHistoricProcessInstanceQuery()
            .processInstanceId(instanceId)
            .singleResult();
        // a missing historic record means the instance is long gone
        return (instance == null) || (instance.getEndTime() != null);
    }

    // Matched by templateKey rather than by row count: a retried notice would push the log count past the rule
    // count, while a rule without templateKey or subject is skipped by RetireNoticeService and can never
    // produce a log, so it is not something a re-send could ever recover.
    private List<RetireNoticeRule> missingNoticeRules(List<RetireNoticeRule> rules, List<RetireNoticeLog> logs) {
        List<String> sentKeys = logs.stream()
            .map(RetireNoticeLog::getTemplateKey)
            .filter(StringUtils::isNotBlank)
            .map(String::trim)
            .toList();
        return rules.stream()
            .filter(rule -> StringUtils.isNotBlank(rule.getTemplateKey()) && StringUtils.isNotBlank(rule.getSubject()))
            .filter(rule -> !sentKeys.contains(rule.getTemplateKey().trim()))
            .toList();
    }

    private String getInstanceStatus(String instanceId) {
        return isProcessFinished(instanceId)
            ? ProcessInstance.ProcessInstanceStatus.COMPLETED.name()
            : ProcessInstance.ProcessInstanceStatus.RUNNING.name();
    }

    private Map<String, Object> getProcessVariables(String instanceId) {
        Map<String, Object> params = new HashMap<>();
        List<HistoricVariableInstance> varHistory = historyService.createHistoricVariableInstanceQuery()
            .processInstanceId(instanceId).list();
        for (HistoricVariableInstance varIns : varHistory) {
            params.put(varIns.getVariableName(), varIns.getValue());
        }
        return params;
    }

    private Stream<RetireItem> filterByUserRole(Stream<RetireItem> current, String user,
                                                RetireItemSearchBean bean, List<Task> tasks) {
        Stream<RetireItem> result = current;
        String stripped = RoleUtil.stripModulePrefix(bean.getRole());
        String roleName = (stripped == null) ? "" : stripped.toLowerCase(Locale.ENGLISH);
        if (RoleUtil.isAdminFamily(roleName)) {
            // An admin role is separated per region group, so the scope is the group this role grants.
            // getRegionGroups takes the unstripped role: it resolves retirement teams for a retire_
            // identifier and leaving teams otherwise, so both spellings of an admin role work, and a
            // role with no team behind it yields nothing instead of failing on a null group.
            Set<Integer> grantedIds = new HashSet<>();
            for (RegionGroup group : groupService.getRegionGroups(user, bean.getRole())) {
                grantedIds.add(group.getId());
            }
            result = result.filter(ri -> {
                EmployeePI employee = ri.getSource().getEmployee();
                if (employee == null) {
                    return false;
                }
                RegionGroup home = groupService.getHomeGroup(employee);
                return home != null && grantedIds.contains(home.getId());
            });
        } else if (roleName.equalsIgnoreCase("manager")) {
            result = result.filter(ri -> ri.getSource().getEmployee().getLineManagerCropId().equalsIgnoreCase(user));
        } else {
            // filter by support roles
            result = current
                .filter(ri -> groupService.hasRetireAccessToEmployee(user, ri.getSource().getEmployee()))
                .filter(ri -> {
                    List<RetireWorkflowDef> defs = defRepo.findByWorkflowOrderByLeadDaysDescAscById(ri.getSource().getWorkflow());
                    return defs.stream().map(RetireWorkflowDef::getModule)
                        .anyMatch(mi -> RoleUtil.supportsRole(mi.getSupportRoles(), mi.getGroup(), bean.getRole()));
                });
            // filter by handle status
            if (bean.getHandleStatus() != null && !bean.getHandleStatus().isEmpty()) {
                result = result.filter(ri -> bean.getHandleStatus().contains(
                    getRequestHandleStatus(ri, bean.getRole(), tasks)));
            }

            List<RetireTeam> localTeams = teamRepo.findAll().stream()
                .filter(t -> RoleUtil.baseName(t.getTeamName(), t.getGroup()).equalsIgnoreCase(bean.getRole()))
                .filter(t -> t.getContactType().equalsIgnoreCase("local"))
                .toList();
            if (!localTeams.isEmpty()) {
                // local contact type, apply LegalEntity+City filtering here
                EmployeePI curUser = memberService.getEmployeeInfo(user);
                List<String> teamMails = localTeams.stream()
                    .flatMap(t -> Arrays.stream(t.getTeamMail().split(",")))
                    .map(String::trim)
                    .toList();
                result = result.filter(ri -> hasAccessTo(ri, curUser, bean.getRole(), teamMails));
            }
        }

        return result;
    }

    private Stream<RetireItem> filterByEmployee(Stream<RetireItem> current, RetireItemSearchBean bean) {
        Stream<RetireItem> result = current;
        if (StringUtils.isNotEmpty(bean.getCropId())) {
            result = result.filter(ri -> ri.getSource().getEmployee().getCropId().equalsIgnoreCase(bean.getCropId()));
        }
        if (StringUtils.isNotEmpty(bean.getEmpNum())) {
            result = result.filter(ri -> ri.getSource().getEmployee().getEmployeeNumber().equalsIgnoreCase(bean.getEmpNum()));
        }
        if (StringUtils.isNotEmpty(bean.getName())) {
            String lower = bean.getName().toLowerCase();
            result = result.filter(ri -> {
                if (StringUtils.isNotBlank(ri.getSource().getEmployee().getName()) && ri.getSource().getEmployee().getName().toLowerCase().contains(lower)) {
                    return true;
                }
                return StringUtils.isNotBlank(ri.getSource().getEmployee().getCropName()) && ri.getSource().getEmployee().getCropName().toLowerCase().contains(lower);
            });
        }
        return result;
    }

    private Stream<RetireItem> filterByConfig(Stream<RetireItem> current, RetireItemSearchBean bean) {
        Stream<RetireItem> result = current;
        // Legal entity and contract type are admin-only filters, and an admin role may carry the retire_
        // module prefix, so the family check runs on the stripped identifier.
        if (RoleUtil.isAdminFamily(RoleUtil.stripModulePrefix(bean.getRole()))) {
            if (bean.getLegalEntity() != null && !bean.getLegalEntity().isEmpty()) {
                result = result.filter(ri -> bean.getLegalEntity().contains(ri.getSource().getEmployee().getCompany()));
            }
            if (bean.getContractType() != null && !bean.getContractType().isEmpty()) {
                result = result.filter(ri -> bean.getContractType().contains(ri.getSource().getContractType()));
            }
        }
        if (bean.getLegalDateSince() != null) {
            result = result.filter(ri -> !ri.getSource().getLegalRetireDate().before(bean.getLegalDateSince()));
        }
        if (bean.getLegalDateBefore() != null) {
            result = result.filter(ri -> !ri.getSource().getLegalRetireDate().after(bean.getLegalDateBefore()));
        }
        if (bean.getActualDateSince() != null) {
            result = result.filter(ri -> ri.getActualRetireDate() != null && !ri.getActualRetireDate().before(bean.getActualDateSince()));
        }
        if (bean.getActualDateBefore() != null) {
            result = result.filter(ri -> ri.getActualRetireDate() != null && !ri.getActualRetireDate().after(bean.getActualDateBefore()));
        }
        return result;
    }

    private boolean hasAccessTo(RetireItem request, EmployeePI curUser, String role, List<String> teamMails) {
        boolean accessToAnyModule = false;
        List<RetireWorkflowDef> defs = defRepo.findByWorkflowOrderByLeadDaysDescAscById(
            request.getSource().getWorkflow());
        List<RetireModule> moduleList = defs.stream()
            .filter(wd -> wd.getModule() != null)
            .map(RetireWorkflowDef::getModule)
            .filter(mi -> RoleUtil.supportsRole(mi.getSupportRoles(), mi.getGroup(), role))
            .toList();
        for (RetireModule module : moduleList) {
            List<RetireModuleContact> contacts = contactRepo.findByModule(module).stream()
                .filter(mc ->
                        mc.getAuthEntity().getLegalEntity().getContent().equalsIgnoreCase(request.getSource().getEmployee().getCompany()) &&
                        mc.getAuthEntity().getCity().getContent().equalsIgnoreCase(request.getSource().getEmployee().getCity())
                       )
                .toList();
            if (contacts.isEmpty() && teamMails.contains(curUser.getCropEmail())) {
                accessToAnyModule = true;
                break;
            } else if (contacts.stream().anyMatch(mc -> mc.getUser().getEmployee().getCropId().equalsIgnoreCase(curUser.getCropId()))) {
                accessToAnyModule = true;
                break;
            }
        }

        return accessToAnyModule;
    }

}
