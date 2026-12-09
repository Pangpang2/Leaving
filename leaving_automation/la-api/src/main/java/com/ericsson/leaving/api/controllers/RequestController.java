package com.ericsson.leaving.api.controllers;

import com.ericsson.leaving.api.models.*;
import com.ericsson.leaving.api.models.jpa.*;
import com.ericsson.leaving.api.security.JwtFilter;
import com.ericsson.leaving.api.services.ContactService;
import com.ericsson.leaving.api.services.MemberService;
import com.ericsson.leaving.api.services.RequestService;
import com.ericsson.leaving.api.services.utils.RoleUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.activiti.api.task.model.Task;
import org.activiti.engine.task.Attachment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.data.util.Pair;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

@RestController
@RequestMapping("/requests")
public class RequestController {

    private final Logger logger = LoggerFactory.getLogger(RequestController.class);

    private final MemberService memberService;
    private final RequestService requestService;
    private final ContactService contactService;
    private final JwtFilter jwtFilter;

    private final String requestNotFound = "Cannot find any request of {}";

    public RequestController(MemberService memberService, RequestService requestService,
                             ContactService contactService, JwtFilter jwtFilter) {
        this.memberService = memberService;
        this.requestService = requestService;
        this.contactService = contactService;
        this.jwtFilter = jwtFilter;
    }

    @PutMapping
    public ResponseEntity<String> createRequest(@RequestHeader String cropId, @RequestBody RequestCreateBean bean) {
        try {
            RequestInfo request;
            try {
                request = requestService.createRequest(cropId.toUpperCase(), bean, true);
                logger.info("Leaving request has been triggered for " + bean.getName());
            } catch (RuntimeException re) {
                logger.error("Error occurred creating the request!", re);
                requestService.sendNotificationError((new ObjectMapper()).writeValueAsString(bean), re);
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(re.getMessage());
            }
            requestService.sendNotificationEmail(request);
            logger.info("Email notifications has been send for " + bean.getName());
            return ResponseEntity.ok("");
        } catch (Exception e) {
            logger.error("Failed to create request!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to create request!");
        }
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportResultResponse<String>> importRequests(
            @RequestHeader String cropId,
            @RequestPart("file") MultipartFile file) throws IOException {
        try {
            return ResponseEntity.ok(requestService.importRequests(cropId.toUpperCase(), file));
        } catch (Exception e) {
            logger.error("Failed to import requests!", e);
            // surface the failure reason to the caller through the same errors structure
            ImportResultResponse<String> failure = new ImportResultResponse<>();
            String message = e.getMessage() != null ? e.getMessage() : "Unexpected error while importing requests.";
            failure.setErrors(List.of(new RowError(0).addValueError("Error", message)));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(failure);
        }
    }

    @PostMapping
    public ResponseEntity<SearchResponse<RequestOverview>> getRequestList(
            @RequestHeader String cropId,
            @RequestParam(required = false, defaultValue = "0") Integer page,
            @RequestParam(required = false, defaultValue = "50") Integer pageSize,
            @RequestBody RequestSearchBean bean) {
        SearchResponse<RequestOverview> response = new SearchResponse<>();
        try {
            logger.info("[{}] Fetching request list with filter: {}, page: {}, pageSize: {}", cropId,
                    (new ObjectMapper()).writeValueAsString(bean), page, pageSize);
            List<Task> tasks = requestService.getAssignedTasks(cropId);
            List<RequestInfo> matches = requestService.getRequests(cropId.toUpperCase(), bean, tasks);
            response.setTotal(matches.size());

            // apply pagination
            page = page < 0 ? 0 : page;
            int startIndex = page * pageSize;
            matches = matches.subList(startIndex, Math.min(startIndex + pageSize, matches.size()));
            if (matches.isEmpty()) {
                return ResponseEntity.ok(response);
            }

            for (RequestInfo request : matches) {
                RequestOverview overview = new RequestOverview();
                overview.setId(request.getId());
                overview.setEmployeeCropId(request.getEmployee().getCropId());
                overview.setEmployeeNumber(request.getEmployee().getEmployeeNumber());
                overview.setEmployeeName(request.getEmployee().getCropName());
                overview.setCity(request.getEmployee().getCity());
                overview.setLegalEntity(request.getWorkflow().getLegalEntity().getContent());
                overview.setContractType(request.getWorkflow().getContractType().getContent());
                overview.setLeaveReason(request.getWorkflow().getLeavingReason().getContent());
                overview.setNoticedDate(request.getNoticeReceivedDate());
                overview.setLastWorkingDate(request.getLastWorkingDate());
                overview.setRequestStatus(request.getStatus());
                overview.setHandleStatus(requestService.getRequestHandleStatus(request, bean.getRole(), tasks));
                overview.setDelegator(request.getDelegator());
                overview.setCompletedItemCount(requestService.getCompletedItemCount(cropId.toUpperCase(), request, false));
                overview.setTotalItemCount(request.getItemList().size());
                response.getResults().add(overview);
            }

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("Failed to retrieve request list!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @GetMapping("/{cropId}")
    public ResponseEntity<RequestOverview> getRequestOverview(@RequestHeader("cropId") String curUserCropId,
                                                              @PathVariable String cropId) {
        Optional<RequestInfo> request = requestService.getLatestRequest(cropId.toUpperCase(), true);
        if (request.isPresent()) {
            RequestOverview overview = new RequestOverview();
            overview.setRequestStatus(request.get().getStatus());
            overview.setNoticedDate(request.get().getNoticeReceivedDate());
            overview.setLastWorkingDate(request.get().getLastWorkingDate());
            return ResponseEntity.ok(overview);
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
        }
    }

    @GetMapping("/{requestId}/checklist")
    public ResponseEntity<RequestChecklist> getRequestChecklist(@RequestHeader String cropId,
                                                                @PathVariable Integer requestId) {
        try {
            RequestChecklist checklist = new RequestChecklist();
            Optional<RequestInfo> request = requestService.getRequestById(requestId);
            if (request.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
            }
            // log time and person
            checklist.setSubmitBy(request.get().getSubmitBy());
            checklist.setSubmitTime(request.get().getSubmitTime());
            checklist.setCompletedBy(request.get().getCompletedBy());
            checklist.setCompleteTime(request.get().getCompleteTime());
            checklist.setCanceledBy(request.get().getCanceledBy());
            checklist.setCancelTime(request.get().getCancelTime());
            // items and status
            checklist.setItemStatusMap(requestService.getChecklistStatus(cropId.toUpperCase(), requestId));
            checklist.setShouldWait(checklist.getItemStatusMap().values().stream()
                    .anyMatch(status -> !status.equalsIgnoreCase("COMPLETED")));
            // look for checklist attachment
            List<RequestAttachment> raList = new ArrayList<>();
            List<Attachment> attachments = requestService.getChecklistAttachments(requestId);
            for (Attachment attach : attachments) {
                RequestAttachment ra = new RequestAttachment();
                ra.setId(attach.getId());
                ra.setName(attach.getName());
                ra.setOwner(attach.getUserId());
                raList.add(ra);
            }
            checklist.setAttachments(raList);
            return ResponseEntity.ok(checklist);
        } catch (Exception e) {
            logger.error("Unexpected error fetching request checklist", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @GetMapping("/{requestId}/export")
    public ResponseEntity<Resource> exportRequestPdf(@RequestHeader("cropId") String curUser,
                                                     @PathVariable Integer requestId) {
        Pair<String, Resource> export = requestService.exportChecklist(curUser.toUpperCase(), requestId);
        if (export == null) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
        String encodedName = URLEncoder.encode(export.getFirst(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedName)
                .body(export.getSecond());
    }

    @GetMapping("/{cropId}/details")
    public ResponseEntity<RequestDetails> getRequestDetails(@RequestHeader("cropId") String curUserCropId,
            @PathVariable String cropId, @RequestParam(required = false) String role,
            @RequestParam(required = false, defaultValue = "false") Boolean related) {
        try {
            Optional<RequestInfo> request = requestService.getLatestRequest(cropId.toUpperCase(), false);
            if (request.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
            }

            EmployeePI curUser = memberService.getEmployeeInfo(curUserCropId);
            List<TeamInfo> localTeams = (role == null) ? Collections.emptyList()
                : contactService.getTeamsByBaseName(role).stream()
                    .filter(t -> t.getContactType().equalsIgnoreCase("local"))
                    .toList();
            List<String> teamMails = localTeams.stream()
                .flatMap(t -> Arrays.stream(t.getTeamMail().split(",")))
                .map(String::trim)
                .toList();

            RequestDetails details = new RequestDetails();
            details.setEmployeeCropId(cropId.toUpperCase());
            details.setEmployeeName(request.get().getEmployee().getCropName());
            details.setLegalEntity(request.get().getWorkflow().getLegalEntity().getContent());
            details.setContractType(request.get().getWorkflow().getContractType().getContent());
            details.setSubmitted(request.get().getSubmitTime() != null);
            details.setCompletedItemCount(requestService.getCompletedItemCount(curUserCropId.toUpperCase(), request.get(), related));
            details.setTotalItemCount(request.get().getItemList().size());
            for (RequestItem item : request.get().getItemList()) {
                if (Boolean.TRUE.equals(related) && role != null && item.getModule().getSupportRoles() != null) {
                    // cross-check with current user authorities
                    if (!RoleUtil.supportsRole(item.getModule().getSupportRoles(), item.getModule().getGroup(), role)) {
                        continue;
                    }
                    // if the team has local contact type,
                    if (!localTeams.isEmpty()) {
                        List<ModuleContact> contacts = item.getModule().getContacts().stream()
                                .filter(mc ->
                                        mc.getAuthEntity().getLegalEntity().getContent().equalsIgnoreCase(request.get().getWorkflow().getLegalEntity().getContent()) &&
                                                mc.getAuthEntity().getCity().getContent().equalsIgnoreCase(request.get().getEmployee().getCity())
                                )
                                .toList();
                        if (contacts.isEmpty()) {
                            if (!teamMails.contains(curUser.getCropEmail())) {
                                continue;
                            }
                        } else if (contacts.stream().noneMatch(mc -> mc.getUser().getEmployee().getCropId().equalsIgnoreCase(curUserCropId))) {
                            continue;
                        }
                    }
                } else if (item.getModule().getProcessId().equalsIgnoreCase("PostSubmit")
                        || item.getModule().getProcessId().equalsIgnoreCase("WeComRemove")) {
                    continue;
                }
                RequestCheckItem checkItem = new RequestCheckItem();
                checkItem.setModule(item.getModule().getProcessId());
                checkItem.setTitle(item.getModule().getName());
                checkItem.setHasAttachment(item.getModule().getAttachment());
                checkItem.setRequestId(item.getRequest().getId());
                checkItem.setInstanceId(item.getItemInstanceId());
                requestService.getModuleTaskDetails(role, item.getItemInstanceId(),
                        item.getModule().getAttachment(), checkItem);
                details.appendItem(item.getModule().getCategory(), checkItem);
            }
            jwtFilter.signInActiviti(cropId.toUpperCase());
            for (RequestCheckGroup group : details.getGroups()) {
                group.getItems().forEach(item -> requestService.getModuleTaskStatus(item, related));
            }
            return ResponseEntity.ok(details);
        } catch (Exception e) {
            logger.error("Failed to get request details!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @PostMapping("/{cropId}/start")
    public ResponseEntity<Boolean> startRequest(@PathVariable String cropId) {
        try {
            logger.info("Starting process for {}", cropId);
            Optional<RequestInfo> request = requestService.getLatestRequest(cropId.toUpperCase(), true);
            if (request.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
            } else {
                requestService.startRequest(request.get());
                return ResponseEntity.ok(true);
            }
        } catch (Exception e) {
            logger.error("Unexpected exception starting a process", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @PostMapping("/{cropId}/submit")
    public ResponseEntity<Boolean> submitRequest(@RequestHeader(name = "cropId") String curUserId,
                                                 @PathVariable String cropId) {
        logger.info("Submitting process for {}", cropId);
        Optional<RequestInfo> request = requestService.getLatestRequest(cropId.toUpperCase(), true);
        if (request.isEmpty()) {
            logger.warn(requestNotFound, cropId);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
        } else {
            requestService.submitRequest(request.get(), curUserId);
            return ResponseEntity.ok(true);
        }
    }

    @PostMapping("/{cropId}/complete")
    public ResponseEntity<Boolean> completeRequest(@RequestHeader("cropId") String curUser, @PathVariable String cropId) {
        logger.info("Completing process for {}", cropId);
        Optional<RequestInfo> request = requestService.getLatestRequest(cropId.toUpperCase(), true);
        if (request.isEmpty()) {
            logger.warn(requestNotFound, cropId);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
        } else {
            requestService.completeRequest(request.get(), curUser);
            return ResponseEntity.ok(true);
        }
    }

    @PostMapping("/{requestId}/cancel")
    public ResponseEntity<Boolean> cancelRequest(@RequestHeader("cropId") String curUser, @PathVariable Integer requestId) {
        logger.info("Cancelling process for {}", requestId);
        Optional<RequestInfo> request = requestService.getRequestById(requestId);
        if (request.isEmpty()) {
            logger.warn(requestNotFound, requestId);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
        } else {
            requestService.cancelRequest(request.get(), curUser);
            return ResponseEntity.ok(true);
        }
    }

    @PostMapping("/{cropId}/delegate/{delegator}")
    public ResponseEntity<Boolean> delegateRequest(@PathVariable String cropId, @PathVariable String delegator) {
        try {
            logger.info("Delegating process for {} to {}", cropId, delegator);
            Optional<RequestInfo> request = requestService.getLatestRequest(cropId.toUpperCase(), true);
            EmployeePI delegateTo = memberService.getEmployeeInfo(delegator);
            if (request.isEmpty()) {
                logger.warn(requestNotFound, cropId);
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
            } else {
                requestService.delegateRequest(request.get(), delegateTo);
                return ResponseEntity.ok(true);
            }
        } catch (Exception e) {
            logger.error(String.format("Failed to delegate request from %s to %s.", cropId, delegator), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }
}
