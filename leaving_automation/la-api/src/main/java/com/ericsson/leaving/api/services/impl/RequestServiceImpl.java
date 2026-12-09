package com.ericsson.leaving.api.services.impl;

import com.ericsson.leaving.api.models.*;
import com.ericsson.leaving.api.models.jpa.*;
import com.ericsson.leaving.api.security.JwtFilter;
import com.ericsson.leaving.api.services.ContactService;
import com.ericsson.leaving.api.services.ContentService;
import com.ericsson.leaving.api.services.MemberService;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.RequestService;
import com.ericsson.leaving.api.services.listeners.RequestImportListener;
import com.ericsson.leaving.api.services.repo.*;
import com.ericsson.leaving.api.services.utils.AESUtil;
import com.ericsson.leaving.api.services.utils.PDFGen;
import com.ericsson.leaving.api.services.utils.RoleUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.activiti.api.process.model.ProcessInstance;
import org.activiti.api.process.model.builders.ProcessPayloadBuilder;
import org.activiti.api.process.model.payloads.DeleteProcessPayload;
import org.activiti.api.process.runtime.ProcessRuntime;
import org.activiti.api.runtime.shared.NotFoundException;
import org.activiti.api.runtime.shared.query.Page;
import org.activiti.api.runtime.shared.query.Pageable;
import org.activiti.api.task.model.Task;
import org.activiti.api.task.model.builders.TaskPayloadBuilder;
import org.activiti.api.task.runtime.TaskRuntime;
import org.activiti.engine.*;
import org.activiti.engine.history.HistoricProcessInstance;
import org.activiti.engine.history.HistoricVariableInstance;
import org.activiti.engine.task.Attachment;
import org.activiti.engine.task.Comment;
import org.activiti.engine.task.IdentityLink;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.fesod.sheet.FesodSheet;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.util.Pair;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.validation.Validator;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.lang.reflect.Method;
import java.sql.Date;
import java.sql.Timestamp;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

@Service
@Transactional(noRollbackFor = ActivitiException.class, isolation = Isolation.READ_COMMITTED)
public class RequestServiceImpl implements RequestService {
    private final Logger logger = LoggerFactory.getLogger(RequestServiceImpl.class);

    private final static List<String> flhModules = Arrays.asList("ForeignLocalHire", "Pension");
    private final static String postSubmit = "PostSubmit";
    private final static String mdppc = "MDPPC";
    private final static String wecomRemove = "WeComRemove";
    private final static String response = "response";

    private final JwtFilter jwtFilter;
    private final RequestRepository requestRepository;
    private final WorkflowRepository workflowRepository;
    private final ModuleRepository moduleRepository;
    private final ActBytesRepository actBytesRepo;
    private final ActAttachmentRepository actAttachRepo;
    private final ProcessRuntime processRuntime;
    private final TaskRuntime taskRuntime;
    private final TaskService taskService;
    private final HistoryService historyService;
    private final MemberService memberService;
    private final ContentService contentService;
    private final ContactService contactService;
    private final RegionGroupService groupService;
    private final AESUtil aesUtil;
    private final Validator validator;

    // the WeCom administrator(s) to notify, deployment specific so it is not kept in the module data
    @Value("${wecom.remove.mail}")
    private String wecomMail;

    public RequestServiceImpl(JwtFilter jwtFilter, RequestRepository requestRepository,
                              WorkflowRepository workflowRepository, ModuleRepository moduleRepository,
                              ActBytesRepository actBytesRepo, ActAttachmentRepository actAttachRepo,
                              ProcessRuntime processRuntime, TaskRuntime taskRuntime, TaskService taskService,
                              HistoryService historyService, MemberService memberService, ContentService contentService,
                              ContactService contactService, RegionGroupService groupService, AESUtil aesUtil,
                              Validator validator) {
        this.jwtFilter = jwtFilter;
        this.requestRepository = requestRepository;
        this.workflowRepository = workflowRepository;
        this.moduleRepository = moduleRepository;
        this.actBytesRepo = actBytesRepo;
        this.actAttachRepo = actAttachRepo;
        this.processRuntime = processRuntime;
        this.taskRuntime = taskRuntime;
        this.taskService = taskService;
        this.historyService = historyService;
        this.memberService = memberService;
        this.contentService = contentService;
        this.contactService = contactService;
        this.groupService = groupService;
        this.aesUtil = aesUtil;
        this.validator = validator;
    }

    private void addModule(List<ModuleInfo> checklist, String moduleName, RegionGroup group) {
        Optional<ModuleInfo> module = moduleRepository.findByProcessIdAndGroup(moduleName, group);
        if (module.isPresent() && checklist.stream().noneMatch(
                mi -> mi.getProcessId().equalsIgnoreCase(moduleName))) {
            checklist.add(module.get());
        }
    }

    @Override
    public Map<String, String> getChecklistStatus(String curUser, Integer requestId) {
        Optional<RequestInfo> curRequest = requestRepository.findById(requestId);
        Map<String, String> statusList = new LinkedHashMap<>();
        if (curRequest.isPresent()) {
            String employee = curRequest.get().getEmployee().getCropId();
            jwtFilter.signInActiviti(employee);
            List<RequestItem> items = curRequest.get().getItemList();
            items.sort(Comparator.comparing(a -> a.getModule().getOrder()));
            for (RequestItem item : items) {
                // WeComRemove is a fire-and-forget notice kicked off right after submission, never an action item
                if (item.getModule().getProcessId().equalsIgnoreCase(postSubmit)
                        || item.getModule().getProcessId().equalsIgnoreCase(wecomRemove)) {
                    continue;
                }
                String status = "";
                // first try to get the status from process instance
                try {
                    HistoricProcessInstance instance = historyService.createHistoricProcessInstanceQuery().processInstanceId(item.getItemInstanceId()).singleResult();
                    // ProcessInstance instance = processRuntime.processInstance(item.getItemInstanceId());
                    if (instance.getEndTime() != null) {
                        status = StringUtils.isEmpty(instance.getDeleteReason()) ? "COMPLETED" : "CANCELLED";
                    } else {
                        status = "IN PROGRESS";
                    }
                } catch (NotFoundException | ActivitiObjectNotFoundException e) {
                    status = "COMPLETED";
                }
                // look for pending items
                Map<String, Object> params = getProcessVariables(item.getItemInstanceId());
                if (isPending(params)) {
                    status = "PENDING";
                }
                statusList.put(item.getModule().getName(), status);
            }
            jwtFilter.signInActiviti(curUser);
        }
        return statusList;
    }

    @Override
    public List<Attachment> getChecklistAttachments(Integer requestId) {
        List<Attachment> attachments = new ArrayList<>();
        Optional<RequestInfo> request = requestRepository.findById(requestId);
        if (request.isPresent()) {
            for (RequestItem item : request.get().getItemList()) {
                List<Attachment> piAttach = taskService.getProcessInstanceAttachments(item.getItemInstanceId());
                attachments.addAll(piAttach);
            }
        }
        return attachments;
    }

    @Override
    public RequestInfo createRequest(String creator, RequestCreateBean bean, Boolean override) {
        // cancel current active request if existed
        Optional<RequestInfo> existing = getLatestRequest(bean.getCropId(), true);
        if (existing.isPresent()) {
            if (override) {
                // cancel the previous request
                existing.ifPresent(ri -> cancelRequest(existing.get(), creator));
            } else {
                // if override is not wanted, return the existing request directly
                return existing.get();
            }
        }

        // validation - employee
        EmployeePI employee;
        try {
            employee = memberService.getEmployeeInfo(bean.getCropId(), true);
        } catch (Exception e) {
            logger.error("Unknown user cropId: {}", bean.getCropId(), e);
            throw new RuntimeException("Unknown user cropId: " + bean.getCropId(), e);
        }
        // the legal entity supplied by the operator wins over the Graph company, so that the access check and
        // the region group below are resolved against the very same value the import listener validated
        if (StringUtils.isNotEmpty(bean.getLegalEntity())) {
            employee.setCompany(bean.getLegalEntity().toUpperCase());
        }
        if (!groupService.hasAccessToEmployee(creator, employee)) {
            logger.error("The current creator {} does NOT have region group access to employee {}", creator, bean.getCropId());
            throw new RuntimeException("Creator does not have access to employee: " + bean.getCropId());
        }
        RegionGroup empGroup = groupService.getHomeGroup(employee);
        // preparation
        Optional<ContentShort> legal = contentService.getMetadataByContent(0, bean.getLegalEntity(), empGroup);
        Optional<ContentShort> contract = contentService.getMetadataByContent(1, bean.getContractType(), empGroup);
        Optional<ContentShort> reason = contentService.getMetadataByContent(2, bean.getLeavingReason(), empGroup);
        // validation - metadata
        if (legal.isEmpty() || contract.isEmpty() || reason.isEmpty()) {
            throw new RuntimeException(String.format("Unrecognized metadata: legal=%s, contract=%s, reason=%s",
                    bean.getLegalEntity(), bean.getContractType(), bean.getLeavingReason()));
        }
        // validation - workflow
        Optional<Workflow> workflow = workflowRepository.findWorkflow(legal.get().getId(), contract.get().getId(),
                reason.get().getId());
        if (workflow.isEmpty()) {
            throw new RuntimeException("Unable to find matching workflow!");
        }
        if (StringUtils.isNotEmpty(bean.getLineManager()) &&
                !bean.getLineManager().equalsIgnoreCase(employee.getLineManagerCropId())) {
            try {
                EmployeePI manager = memberService.getEmployeeInfo(bean.getLineManager());
                memberService.updateLineManager(employee, manager.getCropId());
            } catch (Exception e) {
                logger.error("Unknown line manager cropId: {}", bean.getLineManager(), e);
                throw new RuntimeException("Unknown line manager cropId: " + bean.getLineManager(), e);
            }
        }
        if (StringUtils.isEmpty(employee.getLineManagerCropId())) {
            logger.error("Could not find line manager for user: {}", bean.getCropId());
            throw new RuntimeException("Could not find line manager for user: " + bean.getCropId());
        }
        // create request info
        RequestInfo request = new RequestInfo();
        request.setEmployee(employee);
        request.getEmployee().setEmployeeNumber(bean.getEmployeeNumber());
        request.getEmployee().setCropName(bean.getName());
        request.getEmployee().setCity(bean.getCity());
        request.setWorkflow(workflow.get());
        if (bean.getNoticeDate() != null) {
            request.setNoticeReceivedDate(new Date(bean.getNoticeDate().getTime()));
            request.setMessageReceived(bean.getNoticeDate());
        } else {
            request.setNoticeReceivedDate(new java.sql.Date(System.currentTimeMillis()));
        }
        request.setLastWorkingDate(bean.getLastWorkingDate());
        request.setLeavingReasonSubdivision(bean.getLeavingReasonSubdivision());
        request.setStatus(0); // not start
        request.setCreatedBy(creator);
        request.setCreatedTime(new Timestamp(System.currentTimeMillis()));
        // create process instances for each check item under employee's name
        request.clearItemList();
        jwtFilter.signInActiviti(bean.getCropId());
        List<ModuleInfo> checklist = getChecklist(bean.getCity(), workflow.get());
        // get all team info
        List<TeamInfo> teamInfoList = contactService.getAllTeams();
        for (ModuleInfo module : checklist) {
            triggerModuleProcess(module, request, teamInfoList);
        }
        request = requestRepository.saveAndFlush(request);
        return request;
    }

    // Whole batch runs in a single transaction: if any row fails during creation, all previously
    // created requests and their Activiti process instances in this run are rolled back together.
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public ImportResultResponse<String> importRequests(String operator, MultipartFile file) throws IOException {
        logger.info("[{}] Importing leaving requests from file {}", operator, file.getOriginalFilename());
        validateExcelFile(file);

        RequestImportListener listener = new RequestImportListener(
            validator, operator, memberService, groupService, contentService, workflowRepository);
        FesodSheet.read(file.getInputStream(), RequestImportRow.class, listener)
            .sheet()
            .headRowNumber(1)
            .doRead();

        ImportResultResponse<String> result = new ImportResultResponse<>();
        if (listener.hasError()) {
            result.setErrors(listener.getErrors());
            return result;
        }

        List<RequestCreateBean> beans = listener.getData();
        if (beans.isEmpty()) {
            throw new RuntimeException("Excel file is empty");
        }

        List<RequestInfo> created = new ArrayList<>();
        try {
            for (RequestCreateBean bean : beans) {
                RequestInfo request = createRequest(operator.toUpperCase(), bean, true);
                logger.info("Leaving request has been triggered for " + bean.getName());
                created.add(request);
            }
        } catch (RuntimeException re) {
            // one failed row aborts the whole batch, the rollback is done by the transaction
            logger.error("Error occurred importing {} leaving request(s).", beans.size(), re);
            sendNotificationError((new ObjectMapper()).writeValueAsString(beans), re);
            throw re;
        }
        // the notifications are sent once every row is created: they start a process instance in a
        // separate thread, outside this transaction, so a row that fails later must not leave mails behind
        for (RequestInfo request : created) {
            try {
                sendNotificationEmail(request);
                logger.info("Email notifications has been send for " + request.getEmployee().getCropName());
            } catch (Exception e) {
                // the request itself is created and will be committed, a failed notification must not abort the batch
                logger.error("Failed to send the notification emails for {}!", request.getEmployee().getCropId(), e);
            }
        }
        logger.info("[{}] {} leaving request(s) imported successfully.", operator, created.size());
        result.setImportResults(created.stream().map(r -> r.getEmployee().getCropId()).toList());
        return result;
    }

    private void validateExcelFile(MultipartFile file) {
        String extension = FilenameUtils.getExtension(file.getOriginalFilename());
        if (!StringUtils.equalsAnyIgnoreCase(extension, "xlsx", "xls")) {
            throw new RuntimeException("Only Excel files (.xlsx, .xls) are supported");
        }
    }

    private List<ModuleInfo> getChecklist(String city, Workflow workflow) {
        List<ModuleInfo> checklist = new ArrayList<>(workflow.getModuleList());
        RegionGroup curGroup = workflow.getLegalEntity().getGroup();
        // add specific modules according to employee working city
        if (city.equalsIgnoreCase("beijing")) {
            String residenceModuleName = (curGroup.getGroupName().equalsIgnoreCase("MLC-ENC")) ? "ResidenceHR" : "Residence";
            addModule(checklist, residenceModuleName, curGroup);
            addModule(checklist, "ParkCardReturn", curGroup);
        } else if (city.equalsIgnoreCase("shanghai") || city.equalsIgnoreCase("nanjing")) {
            addModule(checklist, "ParkCardReturn", curGroup);
        }
        return checklist;
    }

    @Override
    public void sendNotificationEmail(RequestInfo request) {
        // trigger email notification
        try {
            Map<String, Object> variables = new HashMap<>();
            variables.put("name", request.getEmployee().getCropName());
            variables.put("employeeEmail", request.getEmployee().getCropEmail());
            variables.put("employeeTemplate", contentService.getNoticeMail(request, "employeeNotice"));
            variables.put("supportEmail", getRequestAllContacts(request, true, false));
            logger.info("the supportEmail is :" + variables.get("supportEmail"));
            variables.put("supportTemplate", contentService.getNoticeMail(request, "supportNotice"));

            ExecutorService es = Executors.newFixedThreadPool(5);
            es.execute(new Runnable() {
                @Override
                public void run() {
                    try{
                        RuntimeService runtimeService = ProcessEngines.getDefaultProcessEngine().getRuntimeService();
                        runtimeService.startProcessInstanceByKey("NoticeReceived", variables);
                    }catch (Exception e){
                        logger.error("Send Request Notice Mail failed!",e);
                    }
                }
            });

            es.shutdown();
        } catch (ActivitiException ae) {
            logger.error("Failed to send notification email!", ae);
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        }
    }

    @Override
    public void sendNotificationError(String request, Exception errorMessage) {
        List<String> adminMails = new ArrayList<>();
        Optional<TeamInfo> adminGroup = contactService.getTeamByName("admin");
        if (adminGroup.isPresent()) {
            if (adminGroup.get().getContactType().equalsIgnoreCase("global")) {
                adminMails.add(adminGroup.get().getTeamMail());
            } else {
                adminMails.addAll(adminGroup.get().getUsers().stream()
                        .map(TeamUser::getEmployee)
                        .map(EmployeePI::getCropEmail)
                        .toList());
            }
        }
        // trigger email notification
        try {
            Map<String, Object> variables = new HashMap<>();
            variables.put("adminMail", String.join(",", adminMails));
            variables.put("errorTemplate", contentService.getErrorTemplate(request, getMessageStack(errorMessage)));

            ExecutorService es = Executors.newFixedThreadPool(5);
            es.execute(() -> {
                try{
                    RuntimeService runtimeService = ProcessEngines.getDefaultProcessEngine().getRuntimeService();
                    runtimeService.startProcessInstanceByKey("NoticeError", variables);
                }catch (Exception e){
                    logger.error("Send Request Error Mail failed!",e);
                }
            });

            es.shutdown();
        } catch (ActivitiException ae) {
            logger.error("Failed to send notification error!", ae);
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        }
    }

    private String getMessageStack(Throwable e) {
        StringBuilder builder = new StringBuilder("<br/>");
        builder.append(e.getMessage());
        if (e.getCause() != null) {
            builder.append(getMessageStack(e.getCause()));
        }
        return builder.toString();
    }

    private String getRequestAllContacts(RequestInfo request, boolean supportOnly, boolean conditionalSkip) {
        List<String> skipRoles = Arrays.asList("gctc", "las");
        List<String> mailList = new ArrayList<>();
        List<ModuleContact> contacts = new ArrayList<>();
        List<ModuleInfo> checklist = request.getItemList().stream().map(RequestItem::getModule).toList();
        if (!supportOnly) {
            // add employee email
            mailList.add(request.getEmployee().getCropEmail());
            // add line manager email
            EmployeePI manager = memberService.getEmployeeInfo(request.getEmployee().getLineManagerCropId());
            mailList.add(manager.getCropEmail());
        }
        for (ModuleInfo module : checklist) {
            logger.info(module.getName()+ " start get kick off emails");
            if (StringUtils.isBlank(module.getSupportRoles())) {
                continue;
            }
            for (String role : module.getSupportRoles().split(",")) {
                if (skipRoles.contains(role)) {
                    if (conditionalSkip) {
                        if (checkConditionalSkip(request, module)) {
                            continue;
                        }
                    } else {
                        // skip sending initial notice to GCTC & LAS team
                        continue;
                    }
                }
                logger.info(module.getName()+" support role has: " +role);
                if (role.equalsIgnoreCase("manager")) {
                    EmployeePI manager = memberService.getEmployeeInfo(request.getEmployee().getLineManagerCropId());
                    mailList.add(manager.getCropEmail());
                } else {
                    addRoleEmails(mailList, contacts, role, request, module);
                }
            }
        }
        mailList.addAll(contacts.stream().map(ModuleContact::getUser)
                .map(TeamUser::getEmployee)
                .map(EmployeePI::getCropEmail)
                .toList());
        String join = String.join(",", mailList.stream().distinct().filter(mail -> mail != null && !mail.isBlank()).toList());
        logger.info("request all supportEmail are : "+ join);
        return join;
    }

    private boolean checkConditionalSkip(RequestInfo request, ModuleInfo module) {
        Optional<RequestItem> curItem = request.getItemList().stream()
                .filter(ri -> Objects.equals(ri.getModule().getId(), module.getId()))
                .findFirst();
        if (curItem.isEmpty()) {
            return true;
        }
        Map<String, Object> vars = getProcessVariables(curItem.get().getItemInstanceId());
        if (module.getProcessId().equalsIgnoreCase("Furniture")) {
            // skip if furniture cost is ZERO
            return vars.containsKey("cost") && vars.get("cost").toString().equalsIgnoreCase("0");
        }
        return false;
    }

    private void addRoleEmails(List<String> mailList, List<ModuleContact> contacts, String role,
                               RequestInfo request, ModuleInfo module) {
        Optional<TeamInfo> team = contactService.getTeamByName(role);
        team.ifPresent(ti -> {
            if (ti.getContactType().equalsIgnoreCase("global")) {
                mailList.addAll(Arrays.asList(ti.getTeamMail().split(",")));
                logger.info("Role: " + role + " is global type, the email is "+ ti.getTeamMail());
            } else {
                List<ModuleContact> moduleContacts = contactService.getModuleContacts(request, module, ti.getId());
                if (moduleContacts.isEmpty()) {
                    mailList.addAll(Arrays.asList(ti.getTeamMail().split(",")));
                    logger.info("Role: " + role + " is local type, using default team mail : " + ti.getTeamMail());
                } else {
                    contacts.addAll(moduleContacts);
                    String moduleEmails = String.join(",", moduleContacts.stream()
                            .map(mc -> mc.getUser().getEmployee().getCropEmail())
                            .toList());
                    logger.info("Role: " + role + " is local type, module contact is : " + moduleEmails);
                }
            }
        });
    }

    @Override
    public List<RequestInfo> getRequests(String curUser, RequestSearchBean bean, List<Task> tasks) {
        logger.debug("start");
        Stream<RequestInfo> requests;
        logger.debug("fetch all");
        // filter by request status
        if (bean.getRequestStatus() != null && !bean.getRequestStatus().isEmpty()) {
            requests = requestRepository.findByStatus(bean.getRequestStatus()).stream();
        } else {
            requests = requestRepository.findAll().stream();
        }
        logger.debug("status filter");

        requests = filterByUserRole(requests, curUser, bean, tasks);
        logger.debug("user role");
        requests = filterByEmployee(requests, bean);
        logger.debug("employee");
        requests = filterByConfig(requests, bean);
        logger.debug("config");

        requests = requests.sorted(Comparator.comparing(RequestInfo::getLastWorkingDate, Comparator.naturalOrder()));
        return requests.toList();
    }

    private Stream<RequestInfo> filterByUserRole(Stream<RequestInfo> current, String user,
                                                 RequestSearchBean bean, List<Task> tasks) {
        Stream<RequestInfo> result = current;
        String roleName = bean.getRole().toLowerCase(Locale.ENGLISH);
        if (roleName.startsWith("admin")) {
            RegionGroup curGroup = groupService.getRegionGroup(user, roleName);
            if (curGroup != null) {
                result = result.filter(ri -> Objects.equals(curGroup.getId(), groupService.getHomeGroup(ri.getEmployee()).getId()));
            }
        } else if (roleName.equalsIgnoreCase("manager")) {
            result = result.filter(ri -> ri.getEmployee().getLineManagerCropId().equalsIgnoreCase(user));
        } else if (roleName.equalsIgnoreCase("delegate")) {
            result = result.filter(ri -> StringUtils.isNotEmpty(ri.getDelegator()) && ri.getDelegator().equalsIgnoreCase(user));
        } else {
            // filter by support roles
            result = current.filter(ri -> groupService.hasAccessToEmployee(user, ri.getEmployee()))
                .filter(ri -> ri.getItemList().stream()
                        .map(RequestItem::getModule)
                        .anyMatch(mi -> RoleUtil.supportsRole(mi.getSupportRoles(), mi.getGroup(), bean.getRole()))
                       );
            // filter by handle status
            if (bean.getHandleStatus() != null && !bean.getHandleStatus().isEmpty()) {
                result = result.filter(ri -> bean.getHandleStatus().contains(getRequestHandleStatus(ri, bean.getRole(), tasks)));
            }
            if (bean.getRole().equalsIgnoreCase("manager")) {
                result = result.filter(ri -> ri.getEmployee().getLineManagerCropId().equalsIgnoreCase(user));
            } else {
                List<TeamInfo> localTeams = contactService.getTeamsByBaseName(bean.getRole()).stream()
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
        }

        return result;
    }

    private boolean hasAccessTo(RequestInfo request, EmployeePI curUser, String role, List<String> teamMails) {
        boolean accessToAnyModule = false;
        List<ModuleInfo> moduleList = request.getItemList().stream()
                .map(RequestItem::getModule)
                .filter(mi -> RoleUtil.supportsRole(mi.getSupportRoles(), mi.getGroup(), role))
                .toList();
        for (ModuleInfo module : moduleList) {
            List<ModuleContact> contacts = module.getContacts().stream()
                    .filter(mc ->
                            mc.getAuthEntity().getLegalEntity().getContent().equalsIgnoreCase(request.getWorkflow().getLegalEntity().getContent()) &&
                            mc.getAuthEntity().getCity().getContent().equalsIgnoreCase(request.getEmployee().getCity())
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

    private Stream<RequestInfo> filterByEmployee(Stream<RequestInfo> current, RequestSearchBean bean) {
        Stream<RequestInfo> result = current;
        if (StringUtils.isNotEmpty(bean.getCropId())) {
            result = result.filter(ri -> ri.getEmployee().getCropId().equalsIgnoreCase(bean.getCropId()));
        }
        if (StringUtils.isNotEmpty(bean.getEmpNum())) {
            result = result.filter(ri -> ri.getEmployee().getEmployeeNumber().equalsIgnoreCase(bean.getEmpNum()));
        }
        if (StringUtils.isNotEmpty(bean.getName())) {
            String lower = bean.getName().toLowerCase();
            result = result.filter(ri -> {
                if (StringUtils.isNotBlank(ri.getEmployee().getName()) && ri.getEmployee().getName().toLowerCase().contains(lower)) {
                    return true;
                }
                return StringUtils.isNotBlank(ri.getEmployee().getCropName()) && ri.getEmployee().getCropName().toLowerCase().contains(lower);
            });
        }
        return result;
    }

    private Stream<RequestInfo> filterByConfig(Stream<RequestInfo> current, RequestSearchBean bean) {
        Stream<RequestInfo> result = current;
        if (bean.getRole().equalsIgnoreCase("admin") || bean.getRole().toLowerCase().startsWith("admin_")) {
            if (bean.getLegalEntity() != null && !bean.getLegalEntity().isEmpty()) {
                result = result.filter(ri -> bean.getLegalEntity().contains(ri.getWorkflow().getLegalEntity().getId()));
            }
            if (bean.getContractType() != null && !bean.getContractType().isEmpty()) {
                result = result.filter(ri -> bean.getContractType().contains(ri.getWorkflow().getContractType().getId()));
            }
            if (bean.getLeaveReason() != null && !bean.getLeaveReason().isEmpty()) {
                result = result.filter(ri -> bean.getLeaveReason().contains(ri.getWorkflow().getLeavingReason().getId()));
            }
        }
        if (bean.getNoticedSince() != null) {
            result = result.filter(ri -> !ri.getNoticeReceivedDate().before(bean.getNoticedSince()));
        }
        if (bean.getNoticedBefore() != null) {
            result = result.filter(ri -> !ri.getNoticeReceivedDate().after(bean.getNoticedBefore()));
        }
        if (bean.getLeaveSince() != null) {
            result = result.filter(ri -> !ri.getLastWorkingDate().before(bean.getLeaveSince()));
        }
        if (bean.getLeaveBefore() != null) {
            result = result.filter(ri -> !ri.getLastWorkingDate().after(bean.getLeaveBefore()));
        }
        return result;
    }

    @Override
    public Optional<RequestInfo> getLatestRequest(String cropId, Boolean activeOnly) {
        List<RequestInfo> requests = requestRepository.findByCropId(cropId);
        if (requests.isEmpty()) {
            return Optional.empty();
        } else {
            if (activeOnly) {
                return requests.stream()
                        .filter(r -> r.getStatus() < 2 && r.getCancelTime() == null && r.getCompleteTime() == null)
                        .findFirst();
            } else {
                return Optional.of(requests.get(0));
            }
        }
    }

    @Override
    public Optional<RequestInfo> getRequestById(Integer requestId) {
        return requestRepository.findById(requestId);
    }

    @Override
    public Integer getRequestHandleStatus(RequestInfo request, String role, List<Task> tasks) {
        List<String> instances = request.getItemList().stream()
            .filter(ri -> RoleUtil.supportsRole(ri.getModule().getSupportRoles(), ri.getModule().getGroup(), role))
            .map(RequestItem::getItemInstanceId).toList();
        if (instances.isEmpty()) {
            return -1;  // nothing to handle
        }
        int completed = historyService.createHistoricProcessInstanceQuery()
                .processInstanceIds(new HashSet<>(instances))
                .finished()
                .list().size();
        if (tasks.stream().anyMatch(t -> instances.contains(t.getProcessInstanceId()))) {
            return 0;  // awaiting approval
        } else if (completed == instances.size()) {
            return 1;  // approved
        } else {
            return 2;  // in progress
        }
    }

    @Override
    public int getCompletedItemCount(String curUser, RequestInfo request, Boolean related) {
        int completed = 0;
        for (RequestItem item : request.getItemList()) {
            Map<String, Object> params = getProcessVariables(item.getItemInstanceId());
            switch (item.getModule().getProcessId()) {
                case "PostSubmit":
                case "PostSubmitHR":
                    completed += Boolean.FALSE.equals(related) ? 1 : 0;
                    break;
                case "MDPMobile":
                case "MDPPC":
                    completed += (Boolean.FALSE.equals(related) && params.containsKey("ticket")) ? 1 : 0;
                    break;
                case "Furniture":
                    boolean noFurnAttach = taskService.getProcessInstanceAttachments(item.getItemInstanceId()).isEmpty();
                    Map<String, Object> furnParams = getProcessVariables(item.getItemInstanceId());
                    if (noFurnAttach && furnParams.containsKey("refund") && Integer.parseInt(furnParams.get("refund").toString()) > 0) {
                        continue;
                    }
                    completed++;
                    break;
                case "WorkInjury":
                    boolean noWiAttach = taskService.getProcessInstanceAttachments(item.getItemInstanceId()).isEmpty();
                    if (noWiAttach && params.containsKey("injury") && Boolean.parseBoolean(params.get("injury").toString())) {
                        continue;
                    }
                    completed++;
                    break;
                case "AirTicket":
                    boolean noAtAttach = taskService.getProcessInstanceAttachments(item.getItemInstanceId()).isEmpty();
                    completed += noAtAttach ? 0 : 1;
                    break;
                default:
                    List<HistoricProcessInstance> hpiList = historyService.createHistoricProcessInstanceQuery()
                            .processInstanceId(item.getItemInstanceId()).finished().list();
                    if (!hpiList.isEmpty() || isPending(params)) {
                        completed++;
                    }
            }
        }
        return completed;
    }

    @Override
    public Map<String, Object> getProcessVariables(String instanceId) {
        Map<String, Object> params = new HashMap<>();
        List<HistoricVariableInstance> varHistory = historyService.createHistoricVariableInstanceQuery()
                .processInstanceId(instanceId).list();
        for (HistoricVariableInstance varIns : varHistory) {
            params.put(varIns.getVariableName(), varIns.getValue());
        }
        return params;
    }

    private boolean isPending(Map<String, Object> params) {
        return params.containsKey(response) &&
                ((String) params.get(response)).equalsIgnoreCase("pending");
    }

    @Override
    public void getModuleTaskStatus(RequestCheckItem checkItem, Boolean related) {
        try {
            ProcessInstance procInstance = processRuntime.processInstance(checkItem.getInstanceId());
            boolean chkModule = (procInstance.getProcessDefinitionKey().equalsIgnoreCase("MDPMobile") ||
                                 procInstance.getProcessDefinitionKey().equalsIgnoreCase(mdppc));
            boolean chkParam = checkItem.getParams().containsKey("ticket");
            if (Boolean.FALSE.equals(related) && (chkModule && chkParam)) {
                checkItem.setStatus(ProcessInstance.ProcessInstanceStatus.COMPLETED.name());
            } else {
                checkItem.setStatus(procInstance.getStatus().name());
            }
        } catch (NotFoundException | ActivitiObjectNotFoundException nfe) {
            checkItem.setStatus(ProcessInstance.ProcessInstanceStatus.COMPLETED.name());
        }
    }

    @Override
    public void getModuleTaskDetails(String role, String instanceId, Boolean attachment,
                                     RequestCheckItem checkItem) {
        // get process variables
        checkItem.setParams(getProcessVariables(instanceId));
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
        checkItem.setComments(comments);
        // get attachments
        List<RequestAttachment> attachments = new ArrayList<>();
        for (Attachment pia : taskService.getProcessInstanceAttachments(instanceId)) {
            RequestAttachment ra = new RequestAttachment();
            ra.setId(pia.getId());
            ra.setName(pia.getName());
            ra.setOwner(pia.getUserId());
            attachments.add(ra);
        }
        checkItem.setAttachments(attachments);
        if (attachment && attachments.isEmpty()) {
            checkItem.setStatus(ProcessInstance.ProcessInstanceStatus.RUNNING.name());
        }
        // find process task ID if any
        Page<Task> tasks = taskRuntime.tasks(Pageable.of(0, 5),
                TaskPayloadBuilder.tasks().withProcessInstanceId(instanceId).build());
        if (!tasks.getContent().isEmpty()) {
            Task firstMatch = tasks.getContent().get(0);
            checkItem.setAssignedTaskId(firstMatch.getId());
            checkItem.setSupportiveTask(firstMatch.getName().startsWith("Support:"));
        }
        // find all task owners
        List<String> pending = new ArrayList<>();
        List<org.activiti.engine.task.Task> allTasks = taskService.createTaskQuery().processInstanceId(instanceId).list();
        for (org.activiti.engine.task.Task task : allTasks) {
            if (task.getAssignee() != null) {
                pending.add(task.getAssignee());
            } else {
                pending.addAll(taskService.getIdentityLinksForTask(task.getId())
                        .stream().map(IdentityLink::getGroupId).toList());
            }
        }
        checkItem.setPending(String.join(", ", pending));
    }

    @Override
    public void startRequest(RequestInfo request) {
        logger.info("Starting request for employee: " + request.getEmployee().getCropId());
        // update the request status & start time
        request.setStatus(1); // started
        request.setStartTime(new Timestamp(System.currentTimeMillis()));
        requestRepository.saveAndFlush(request);
    }

    @Override
    public void submitRequest(RequestInfo request, String submitBy) {
        logger.info("Employee " + request.getEmployee().getCropId() + " has submitted his request.");
        // update the request status & start time
        request.setSubmitBy(submitBy);
        request.setSubmitTime(new Timestamp(System.currentTimeMillis()));
        // trigger post-submit process
        RegionGroup empGroup = groupService.getHomeGroup(request.getEmployee());
        Optional<ModuleInfo> mdlPostSubmit = moduleRepository.findByProcessIdAndGroup(postSubmit, empGroup);
        List<TeamInfo> teamInfoList = contactService.getAllTeams();
        mdlPostSubmit.ifPresent(mi -> triggerModuleProcess(mi, request, teamInfoList));
        // WeCom removal only exists as a module of the ENC group, so the same lookup resolves to nothing
        // for any other region group and no notice is sent there
        Optional<ModuleInfo> mdlWeComRemove = moduleRepository.findByProcessIdAndGroup(wecomRemove, empGroup);
        mdlWeComRemove.ifPresent(mi -> triggerModuleProcess(mi, request, teamInfoList));
        requestRepository.saveAndFlush(request);
    }

    private void triggerModuleProcess(ModuleInfo module, RequestInfo request, List<TeamInfo> teamInfoList) {
        String procKey = module.getProcessId();
        EmployeePI employee = request.getEmployee();
        String employeeMail = employee.getCropEmail();
        // if this request is delegated by someone else, send email to the delegator instead of employee himself
        if (StringUtils.isNotEmpty(request.getDelegator())) {
            EmployeePI delegator = memberService.getEmployeeInfo(request.getDelegator());
            employeeMail = delegator.getCropEmail();
        }
        // variable map
        Map<String, Object> variables = new HashMap<>();
        variables.put("self", employee.getCropId());
        variables.put("name", employee.getCropName());
        variables.put("manager", employee.getLineManagerCropId());
        variables.put("employeeMail", employeeMail);
        variables.put("rejectTemplate", contentService.getRejectNotify(module));
        // add remind due date and remind notice
        variables.put("remindTimeCycle",module.getRemindTime());
        variables.put("remindNotice",contentService.getRemindNotice(request));
        variables.put("taskNoticeTemplate", contentService.getTaskNoticeTemplate(request, module));
        variables.put("groupSuffix", module.getGroup().getRoleSuffix().replace("-", "_").toUpperCase());
        // complex variable for FLH module
        if (flhModules.stream().anyMatch(moduleName -> module.getProcessId().startsWith(moduleName))) {
            variables.put("isForeign", request.getWorkflow().getContractType().getContent().equalsIgnoreCase("foreign"));
        }
        // mdppc - send email to FESCO after IT approved
        if (module.getProcessId().startsWith(mdppc)) {
            // There is no Fesco team in ENC group, HR will take over their tasks
            String teamName = module.getGroup().getGroupName().equalsIgnoreCase("MLC-ENC") ? "hr" : "fesco";
            // look for handler team
            Optional<TeamInfo> handlerTeam = teamInfoList.stream()
                    .filter(team -> teamName.equalsIgnoreCase(team.getTeamName()))
                    .findFirst();
            assert handlerTeam.isPresent();
            String handlerMail = handlerTeam.get().getTeamMail();
            if ("local".equalsIgnoreCase(handlerTeam.get().getContactType())) {
                // look for handler team members who will in charge of PostSubmit for this request
                Optional<ModuleInfo> postModule = moduleRepository.findByProcessIdAndGroup("PostSubmit", module.getGroup());
                assert postModule.isPresent();
                List<ModuleContact> moduleContacts = contactService.getModuleContacts(request, postModule.get(),
                        handlerTeam.get().getId());
                if (!moduleContacts.isEmpty()) {
                    handlerMail = String.join(",",
                            moduleContacts.stream().map(ModuleContact::getUser)
                                    .map(TeamUser::getEmployee)
                                    .map(EmployeePI::getCropEmail)
                                    .toList());
                }
            }
            variables.put("fescoMail", handlerMail);
            variables.put("fescoNotice", contentService.getFescoNoticeAfterItApprove(request.getEmployee()));
        }
        // WeCom removal: only a notification mail, nobody has to approve anything
        if (wecomRemove.equalsIgnoreCase(module.getProcessId())) {
            variables.put("wecomMail", wecomMail);
            variables.put("wecomNotice", contentService.getWecomNotice(employee));
        }
        // postSubmit notice template
        if (module.getProcessId().startsWith(postSubmit)) {
            // set employee notice
            variables.put("employeeNotice", contentService.getEmployeePostNotice(module.getGroup()));
            // set manager notice
            EmployeePI manager = memberService.getEmployeeInfo(employee.getLineManagerCropId());
            variables.put("managerMail", manager.getCropEmail());
            variables.put("managerNotice", contentService.getManagerPostNotice(employee));
        }
        // check team type and handle variables
        for (String role : module.getSupportRoles().split(",") ) {
            teamInfoList.stream().filter(team -> role.equalsIgnoreCase(team.getTeamName()))
                    .findFirst()
                    .ifPresent(teamInfo -> handleTeamInfo(teamInfo,variables,module,request));
        }
        prepareVariables(variables, module, request);
        ProcessInstance instance = processRuntime.start(ProcessPayloadBuilder
                .start()
                .withName(procKey)
                .withProcessDefinitionKey(procKey)
                .withVariables(variables)
                .build());
        RequestItem item = new RequestItem();
        item.setRequest(request);
        item.setModule(module);
        item.setItemInstanceId(instance.getId());
        request.getItemList().add(item);
        logger.info("- kicked off process " + procKey);
    }

    private void handleTeamInfo(TeamInfo teamInfo, Map<String, Object> variables, ModuleInfo module, RequestInfo request) {
        if ("global".equalsIgnoreCase(teamInfo.getContactType())){
            if (StringUtils.isEmpty((String)variables.get("teamEmail"))){
                variables.put("teamEmail",teamInfo.getTeamMail());
            }else{
                String emails = variables.get("teamEmail") + "," + teamInfo.getTeamMail();
                variables.put("teamEmail",emails);
            }
            if (StringUtils.isEmpty((String)variables.get("candidateGroup"))){
                variables.put("candidateGroup",teamInfo.getTeamName());
            }else{
                String teamNames = variables.get("candidateGroup") + "," + teamInfo.getTeamName();
                variables.put("candidateGroup",teamNames);
            }
        }else if ("local".equalsIgnoreCase(teamInfo.getContactType())){
            // variable key
            String teamName = teamInfo.getTeamName();
            if (teamName.equalsIgnoreCase("t&e")) {
                teamName = "tne";
            }
            String key = teamName + "CandidateUsers";
            // get candidate users
            List<ModuleContact> moduleContacts = contactService.getModuleContacts(request, module, teamInfo.getId());
            if (moduleContacts.isEmpty()) {
                variables.put(key, teamInfo.getTeamMail());
            } else {
                String mails = String.join(",",
                        moduleContacts.stream().map(ModuleContact::getUser)
                                .map(TeamUser::getEmployee)
                                .map(EmployeePI::getCropEmail)
                                .toList());
                variables.put(key, mails);
            }
        }
    }

    private void prepareVariables(Map<String, Object> variables, ModuleInfo module, RequestInfo request) {
        for (ModuleProperty prop : module.getPropertyList()) {
            String propValue = prop.getPropertyValue();
            Object actualValue = null;
            if (propValue.startsWith("${")){
                String[] reflect = propValue.substring(2, propValue.length() - 1).split("[.]");
                try {
                    actualValue = switch (reflect[0]) {
                        case "employee" -> {
                            Method getEmployee = request.getEmployee().getClass().getDeclaredMethod(reflect[1]);
                            String value = (String) getEmployee.invoke(request.getEmployee());
                            if (reflect[1].equalsIgnoreCase("getPhone") ||
                                    reflect[1].equalsIgnoreCase("getEmail")) {
                                value = aesUtil.decode(value, request.getEmployee().getSalt());
                            }
                            yield value;
                        }
                        case "request" -> {
                            Method getRequest = request.getClass().getDeclaredMethod(reflect[1]);
                            yield getRequest.invoke(request);
                        }
                        case "manager" -> {
                            EmployeePI manager = memberService.getEmployeeInfo(request.getEmployee().getLineManagerCropId());
                            Method getManager = manager.getClass().getDeclaredMethod(reflect[1]);
                            yield getManager.invoke(manager);
                        }
                        default -> propValue.substring(2, propValue.length() - 1);
                    };
                } catch (Exception ignore) {}
            } else {
                actualValue = propValue;
            }
            variables.put(prop.getPropertyKey(), actualValue);
        }
    }

    @Override
    public void cancelRequest(RequestInfo request, String canceledBy) {
        logger.info("Canceling request for employee {}", request.getEmployee().getCropId());
        // update the request status & cancel time
        request.setStatus(3); // cancelled
        request.setCanceledBy(canceledBy);
        request.setCancelTime(new Timestamp(System.currentTimeMillis()));
        requestRepository.saveAndFlush(request);
        logger.info("- request updated");
        // send cancellation notice email
        sendCancellationEmail(request);
        logger.info("- notification email sent");
        // cancel all running processes
        jwtFilter.signInActiviti(request.getEmployee().getCropId().toUpperCase());
        for (RequestItem item : request.getItemList()) {
            try {
                DeleteProcessPayload payload = ProcessPayloadBuilder.delete(item.getItemInstanceId());
                payload.setReason("HR Cancellation");
                processRuntime.delete(payload);
            } catch (Exception e) {
                logger.warn("Cannot delete process instance {} due to permission issue.", item.getItemInstanceId());
            }
        }
        logger.info("- processes deleted");
    }

    private void sendCancellationEmail(RequestInfo request) {
        // trigger email notification
        try {
            Map<String, Object> variables = new HashMap<>();
            variables.put("name", request.getEmployee().getCropName());
            variables.put("notifyEmail", getRequestAllContacts(request, false, true));
            logger.info("the notifyEmail is :" + variables.get("notifyEmail"));
            variables.put("mailTemplate", contentService.getCancellationTemplate(request));

            ExecutorService es = Executors.newFixedThreadPool(5);
            es.execute(new Runnable() {
                @Override
                public void run() {
                    try{
                        RuntimeService runtimeService = ProcessEngines.getDefaultProcessEngine().getRuntimeService();
                        runtimeService.startProcessInstanceByKey("CancelNotice", variables);
                    }catch (Exception e){
                        logger.error("Send Cancellation Mail failed!",e);
                    }
                }
            });

            es.shutdown();
        } catch (ActivitiException ae) {
            logger.error("Failed to send cancellation email!", ae);
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        }
    }

    @Override
    public void completeRequest(RequestInfo request, String completedBy) {
        // update the request status & complete time
        request.setStatus(2); // completed
        request.setCompletedBy(completedBy);
        request.setCompleteTime(new Timestamp(System.currentTimeMillis()));
        requestRepository.saveAndFlush(request);
    }

    @Override
    public void delegateRequest(RequestInfo request, EmployeePI delegateTo) {
        jwtFilter.signInActiviti(request.getEmployee().getCropId());
        // update the request
        request.setDelegator(delegateTo.getCropId());
        request.setDelegateTime(new Timestamp(System.currentTimeMillis()));
        // query for current tasks that belongs to this request
        List<String> instances = request.getItemList().stream().map(RequestItem::getItemInstanceId).toList();
        List<Task> curTasks = getAssignedTasks(request.getEmployee().getCropId());
        curTasks = curTasks.stream().filter(task -> instances.contains(task.getProcessInstanceId())).toList();
        for (Task task : curTasks) {
            // delegate current tasks to the new person
            taskService.delegateTask(task.getId(), delegateTo.getCropId());
        }
        // update process variables so future tasks or emails can be sent to the delegator
        Map<String, Object> updatedVariables = new HashMap<>();
        updatedVariables.put("self", delegateTo.getCropId());
        updatedVariables.put("employeeMail", delegateTo.getCropEmail());
        for (RequestItem item : request.getItemList()) {
            try {
                ProcessInstance instance = processRuntime.processInstance(item.getItemInstanceId());
                if (instance == null) {
                    continue;
                }
            } catch (NotFoundException nfe) {
                continue;
            }
            processRuntime.setVariables(ProcessPayloadBuilder.setVariables(item.getItemInstanceId())
                    .withVariables(updatedVariables).build());
        }
        requestRepository.saveAndFlush(request);
        sendDelegationEmail(request, delegateTo);
    }

    private void sendDelegationEmail(RequestInfo request, EmployeePI delegateTo) {
        // trigger email notification
        try {
            EmployeePI manager = memberService.getEmployeeInfo(request.getEmployee().getLineManagerCropId());

            Map<String, Object> variables = new HashMap<>();
            variables.put("name", request.getEmployee().getCropName());
            variables.put("delegateEmail", delegateTo.getCropEmail());
            variables.put("managerEmail", manager.getCropEmail());
            variables.put("template", contentService.getDelegationTemplate(request));

            ExecutorService es = Executors.newFixedThreadPool(5);
            es.execute(new Runnable() {
                @Override
                public void run() {
                    try{
                        RuntimeService runtimeService = ProcessEngines.getDefaultProcessEngine().getRuntimeService();
                        runtimeService.startProcessInstanceByKey("DelegateNotice", variables);
                    }catch (Exception e){
                        logger.error("Send Delegation Mail failed!",e);
                    }
                }
            });

            es.shutdown();
        } catch (ActivitiException ae) {
            logger.error("Failed to send cancellation email!", ae);
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        }
    }

    @Override
    public Pair<String, Resource> exportChecklist(String curUser, Integer requestId) {
        try {
            Optional<RequestInfo> request = requestRepository.findById(requestId);
            if (request.isPresent()) {
                RegionGroup empGroup = groupService.getHomeGroup(request.get().getEmployee());
                String region = request.get().getEmployee().getRegion();
                // region might be null
                if (StringUtils.isNotEmpty(region)){
                    region = region.toLowerCase();
                }
                PDFGen.initFonts();
                PDFGen.initModuleWording();
                PDFGen.addContent(memberService, historyService, request.get(), aesUtil,
                        contentService.getReminder("reminder1", empGroup),
                        contentService.getReminder("reminder2", empGroup));
                if (request.get().getWorkflow().getModuleList().stream()
                        .anyMatch(mi -> mi.getProcessId().equalsIgnoreCase("ResignationLetter"))) {
                    PDFGen.addContent(contentService.getResignationLetter(request.get(), true));
                }
                // service invention
                String actual = Jsoup.clean(contentService.getServiceInvention(true, empGroup), Safelist.basic());
                actual = actual.replace("\n", "\r\n");
                while (actual.contains("<")) {
                    int start = actual.indexOf("<");
                    int end = actual.indexOf(">", start);
                    String tag = actual.substring(start, end+1);
                    actual = actual.replace(tag, "");
                }
                actual = "职务发明创造知情暨承诺书\r\n" +
                        "Acknowledgement and Commitment of Service Inventions\r\n\r\n" + actual;
                PDFGen.addContent(actual);
                return Pair.of("checklist.pdf", new ByteArrayResource(PDFGen.generate().toByteArray()));
            }
        } catch (Exception e) {
            logger.error("Error occurred while generating PDF contents.", e);
        }
        return null;
    }

    @Override
    public Optional<Task> getTaskByID(String taskId) {
        return Optional.ofNullable(taskRuntime.task(taskId));
    }

    @Override
    public List<Task> getAssignedTasks(String assignee) {
        List<Task> tasks = new ArrayList<>();
        List<String> moduleIds = moduleRepository.findAll().stream()
            .map(ModuleInfo::getProcessId)
            .toList();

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
    public void claimTask(Task task, String assignee) {
        // taskService.claim(task.getId(), assignee);
        taskRuntime.claim(TaskPayloadBuilder.claim()
                .withTaskId(task.getId())
                .withAssignee(assignee)
                .build());
    }

    // Returns whether the task actually ended up completed: a "pending" response keeps it open even when
    // completion was requested, and callers must not treat the step as finished in that case.
    @Override
    public boolean updateTask(Task task, Map<String, Object> params, String comment, Boolean complete) {
        if (StringUtils.isNotEmpty(comment)) {
            taskService.addComment(task.getId(), task.getProcessInstanceId(), comment);
            params.put("comment", comment);
        }
        if (!params.isEmpty()) {
            taskService.setVariables(task.getId(), params);
            // if the support team responded with "pending", do not complete the task
            if (params.containsKey(response) &&
                    ((String) params.get(response)).equalsIgnoreCase("pending")) {
                return false;
            }
        }
        if (complete) {
            // not blank owner means this is a delegated task
            if (StringUtils.isNotBlank(task.getOwner())) {
                taskService.resolveTask(task.getId());
            }
            taskService.complete(task.getId(), params);
            logger.info("Task {} completed", task.getId());
            return true;
        }
        return false;
    }

    @Override
    public void addAttachment(String owner, String instanceId, MultipartFile attachment) throws IOException {
        if (attachment != null && attachment.getOriginalFilename() != null) {
            // bytearray content
            ActBytes bytes = new ActBytes();
            bytes.setId(UUID.randomUUID().toString());
            bytes.setVersion(1);
            bytes.setBytes(attachment.getBytes());
            bytes = actBytesRepo.saveAndFlush(bytes);
            // attachment itself
            ActAttachment attach = new ActAttachment();
            attach.setId(UUID.randomUUID().toString());
            attach.setVersion(1);
            attach.setUser(owner);
            attach.setName(attachment.getOriginalFilename());
            attach.setDescription("Task Attachment");
            attach.setType("task");
            attach.setProcessInstanceId(instanceId);
            attach.setTime(new Timestamp(System.currentTimeMillis()));
            attach.setContent(bytes);
            // save now
            actAttachRepo.saveAndFlush(attach);
        }
    }

    @Override
    public Pair<String, Resource> getAttachment(String fileId) throws IOException {
        Attachment target = taskService.getAttachment(fileId);
        byte[] fileData;
        try (InputStream is = taskService.getAttachmentContent(target.getId())) {
            fileData = is.readAllBytes();
            logger.info("Read {} bytes", fileData.length);
        }
        return Pair.of(target.getName(), new ByteArrayResource(fileData));
    }

    @Override
    public void removeAttachment(String fileId) {
        Attachment target = taskService.getAttachment(fileId);
        if (target != null) {
            taskService.deleteAttachment(target.getId());
        }
    }

    @Override
    public Timestamp getLastRequestSyncTime() {
        Optional<RequestInfo> request = requestRepository.findLastSyncedRequest();
        return request.map(RequestInfo::getMessageReceived).orElse(null);
    }
}
