package com.ericsson.leaving.api.controllers;

import com.ericsson.leaving.api.models.BulkCompleteBean;
import com.ericsson.leaving.api.models.TaskCompleteBean;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.RequestInfo;
import com.ericsson.leaving.api.models.jpa.RequestItem;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.RequestService;
import com.ericsson.leaving.api.services.RetireItemService;
import com.ericsson.leaving.api.services.RetirementTriggerService;
import com.ericsson.leaving.api.services.utils.RoleUtil;

import org.activiti.api.task.model.Task;
import org.apache.commons.lang3.StringUtils;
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

import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/tasks")
public class TaskController {
    private final Logger logger = LoggerFactory.getLogger(TaskController.class);

    private final RequestService requestService;
    private final RetireItemService retireService;
    private final RetirementTriggerService retirementTriggerService;
    private final RegionGroupService groupService;

    public TaskController(RequestService requestService, RetireItemService retireService,
                          RetirementTriggerService retirementTriggerService,
                          RegionGroupService groupService) {
        this.requestService = requestService;
        this.retireService = retireService;
        this.retirementTriggerService = retirementTriggerService;
        this.groupService = groupService;
    }

    @PostMapping("/attach")
    public ResponseEntity<Boolean> addAttachment(@RequestHeader String cropId, @RequestPart String instanceId,
                                                 @RequestPart MultipartFile attachment) {
        logger.info(String.format("%s is uploading attachment to instance: %s", cropId, instanceId));
        try {
            requestService.addAttachment(cropId.toUpperCase(), instanceId, attachment);
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Failed to add attachment for instance " + instanceId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @GetMapping("/attach")
    public ResponseEntity<Resource> fetchAttachment(@RequestHeader String cropId, @RequestParam String id) {
        logger.info(String.format("%s is requesting to fetch attachment with id: %s", cropId, id));
        try {
            Pair<String, Resource> file = requestService.getAttachment(id);
            if (file != null) {
                String encodedName = URLEncoder.encode(file.getFirst(), StandardCharsets.UTF_8)
                        .replace("+", "%20");
                return ResponseEntity.ok()
                        .contentType(MediaType.APPLICATION_PDF)
                        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedName)
                        .body(file.getSecond());
            } else {
                logger.error("Cannot find the attachment with given id.");
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
            }
        } catch (IOException e) {
            logger.error("Exception occurred while downloading the attachment.", e);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
        }
    }

    @DeleteMapping("/attach")
    public ResponseEntity<Boolean> deleteAttachment(@RequestHeader String cropId, @RequestParam String id) {
        logger.info(String.format("%s is requesting to delete attachment with id: %s", cropId, id));
        try {
            requestService.removeAttachment(id);
            return ResponseEntity.ok(true);
        } catch (FileNotFoundException e) {
            logger.error("Cannot find the attachment with given id.");
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
        }
    }

    @PostMapping("/{taskId}/save")
    public ResponseEntity<Boolean> saveTask(@RequestHeader String cropId, @PathVariable String taskId,
                                            @RequestBody TaskCompleteBean bean) {
        try {
            Optional<Task> curTask = requestService.getTaskByID(taskId);
            if (curTask.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
            } else {
                if (curTask.get().getAssignee()== null) {
                    // claim the task first
                    requestService.claimTask(curTask.get(), cropId.toUpperCase());
                }
                requestService.updateTask(curTask.get(), bean.getParams(), bean.getComment(), false);
                return ResponseEntity.ok(true);
            }
        } catch (Exception e) {
            logger.error("Failed to save task " + taskId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @PostMapping("/{taskId}/complete")
    public ResponseEntity<Boolean> completeTask(@RequestHeader String cropId, @PathVariable String taskId,
                                                @RequestParam(required = false) String role,
                                                @RequestBody TaskCompleteBean bean) {
        try {
            Optional<Task> curTask;
            if (RoleUtil.isAdminFamily(RoleUtil.stripModulePrefix(role))) {
                // Admin acting on behalf of the assignee or support team: the ordinary lookup filters by
                // candidate visibility, which an admin lacks for these tasks, so the task is resolved and
                // claimed through the retirement-scoped admin path instead. Rejections answer 403.
                try {
                    List<RegionGroup> userGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);
                    curTask = Optional.of(retirementTriggerService.prepareAdminCompletion(
                            cropId.toUpperCase(), userGroups, taskId));
                } catch (RuntimeException re) {
                    logger.error("Rejected admin on-behalf completion of task " + taskId, re);
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(false);
                }
                // the task history keeps the original assignee for manager tasks, so the comment is what
                // attributes the action to the admin
                bean.setComment(onBehalfComment(cropId, bean.getComment()));
            } else {
                curTask = requestService.getTaskByID(taskId);
            }
            if (curTask.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
            } else {
                if (curTask.get().getAssignee()== null) {
                    // claim the task first
                    requestService.claimTask(curTask.get(), cropId.toUpperCase());
                }
                boolean completed = requestService.updateTask(curTask.get(), bean.getParams(), bean.getComment(), true);

                // special handler for Retirement modules
                if (curTask.get().getProcessDefinitionId().startsWith("Retirement")) {
                    if (curTask.get().getProcessDefinitionId().startsWith("RetirementDateConfirm") &&
                       bean.getParams().containsKey("actualDate")) {
                        retireService.setActualDate(
                            curTask.get().getProcessInstanceId(),
                            LocalDate.parse(bean.getParams().get("actualDate").toString())
                        );
                    }
                    // the Fesco review process ends whichever way the team decided, so the decision is
                    // recorded on the item; a "pending" response never reaches here (completed is false)
                    if (curTask.get().getProcessDefinitionId().startsWith("RetirementReviewCBC") &&
                       completed && bean.getParams().containsKey("response")) {
                        retireService.setFescoReviewResult(
                            curTask.get().getProcessInstanceId(),
                            bean.getParams().get("response").toString()
                        );
                    }
                    // a "pending" response leaves the task open, so the step is not up for advancing yet.
                    // Advancing is a follow-up side-effect: the task is already completed and committed, so a
                    // failure here must not fail the request — RetirementTriggerBot retries the item next run.
                    if (completed) {
                        try {
                            retirementTriggerService.advanceItem(curTask.get().getProcessInstanceId());
                        } catch (Exception e) {
                            logger.error("Task {} completed, but its retirement item did not advance", taskId, e);
                        }
                    }
                }
                
                return ResponseEntity.ok(true);
            }
        } catch (Exception e) {
            logger.error("Failed to complete task " + taskId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    private String onBehalfComment(String cropId, String comment) {
        String prefix = "[On behalf by admin " + cropId.toUpperCase() + "]";
        return StringUtils.isBlank(comment) ? prefix : prefix + " " + comment;
    }

    @PostMapping("/bulk")
    public ResponseEntity<Integer> bulkCompleteTasks(@RequestHeader String cropId, @RequestBody BulkCompleteBean bean) {
        try {
            List<String> instances = new ArrayList<>();
            boolean isPending = bean.getParams().get("response").toString().equalsIgnoreCase("pending");
            for (Integer requestId : bean.getRequestIds()) {
                Optional<RequestInfo> request = requestService.getRequestById(requestId);
                request.ifPresent(requestInfo -> instances.addAll(
                        requestInfo.getItemList().stream()
                                .filter(ri -> !isPending || ri.getModule().getAllowPending())
                                .map(RequestItem::getItemInstanceId)
                                .toList())
                );
            }
            List<Task> tasks = requestService.getAssignedTasks(null);
            int completed = 0;
            tasks = tasks.stream().filter(task -> instances.contains(task.getProcessInstanceId())).toList();
            for (Task curTask : tasks) {
                if (curTask.getAssignee()== null) {
                    // claim the task first
                    requestService.claimTask(curTask, cropId.toUpperCase());
                }
                requestService.updateTask(curTask, bean.getParams(), bean.getComment(), true);
                completed++;
            }
            return ResponseEntity.ok(completed);
        } catch (Exception e) {
            logger.error("Failed to bulk update tasks!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(-1);
        }
    }
}
