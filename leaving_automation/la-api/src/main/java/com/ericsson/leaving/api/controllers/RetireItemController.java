package com.ericsson.leaving.api.controllers;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.activiti.api.task.model.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import com.ericsson.leaving.api.models.SearchResponse;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.retire.RetireItemBrief;
import com.ericsson.leaving.api.models.retire.RetireItemCorrectionBean;
import com.ericsson.leaving.api.models.retire.RetireItemCreateBean;
import com.ericsson.leaving.api.models.retire.RetireItemDetails;
import com.ericsson.leaving.api.models.retire.RetireItemSearchBean;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.RetireItemService;
import com.ericsson.leaving.api.services.RetirementTriggerService;
import com.ericsson.leaving.api.services.utils.RoleUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/retire/items")
public class RetireItemController {
    private final Logger logger = LoggerFactory.getLogger(RequestController.class);

    private final RetireItemService itemService;
    private final RegionGroupService groupService;
    private final RetirementTriggerService triggerService;

    public RetireItemController(RetireItemService itemService, RegionGroupService groupService,
                                RetirementTriggerService triggerService) {
        this.itemService = itemService;
        this.groupService = groupService;
        this.triggerService = triggerService;
    }

    @PostMapping
    public ResponseEntity<SearchResponse<RetireItemBrief>> getRequestList(
        @RequestHeader String cropId,
        @RequestParam(required = false, defaultValue = "0") Integer page,
        @RequestParam(required = false, defaultValue = "50") Integer pageSize,
        @RequestBody RetireItemSearchBean bean) {
        SearchResponse<RetireItemBrief> response = new SearchResponse<>();
        try {
            logger.info("[{}] Fetching retirement items with filter: {}, page: {}, pageSize: {}", cropId,
                        (new ObjectMapper()).writeValueAsString(bean), page, pageSize);
            List<Task> tasks = itemService.getAssignedTasks(cropId);
            List<RetireItem> matches = itemService.getRequests(cropId.toUpperCase(), bean, tasks);
            response.setTotal(matches.size());

            // apply pagination
            page = page < 0 ? 0 : page;
            int startIndex = page * pageSize;
            List<RetireItem> paged = matches.subList(startIndex, Math.min(startIndex + pageSize, matches.size()));
            if (paged.isEmpty()) {
                return ResponseEntity.ok(response);
            }

            LocalDate today = LocalDate.now();
            for (RetireItem item : paged) {
                RetireItemBrief brief = item.toItemBrief(today);
                brief.setHandleStatus(itemService.getRequestHandleStatus(item, bean.getRole(), tasks));
                response.getResults().add(brief);
            }
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("Failed to retrieve request list!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    // PUT, not POST: POST /retire/items is already the search. Mirrors the PUT /requests contract — a
    // rejection comes back as 404 carrying the reason so the create dialog can show it verbatim.
    @PutMapping
    public ResponseEntity<String> createItem(
        @RequestHeader String cropId,
        @RequestParam(required = false) String role,
        @Validated @RequestBody RetireItemCreateBean bean) {
        try {
            List<RegionGroup> userGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);
            return ResponseEntity.ok(triggerService.createItem(cropId.toUpperCase(), userGroups, bean));
        } catch (RuntimeException re) {
            logger.error("Rejected creating retirement item!", re);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(re.getMessage());
        } catch (Exception e) {
            logger.error("Failed to create retirement item!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to create retirement item!");
        }
    }

    // Soft delete: closes the item and cancels every Activiti process still running under it. The parent
    // source is left alone, so withdrawing a milestone does not also withdraw the employee's retirement.
    @DeleteMapping("/{id}")
    public ResponseEntity<String> cancelItem(
        @RequestHeader String cropId,
        @RequestParam(required = false) String role,
        @PathVariable Integer id,
        @RequestParam(required = false) String reason) {
        try {
            List<RegionGroup> userGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);
            return ResponseEntity.ok(triggerService.cancelItem(cropId.toUpperCase(), userGroups, id, reason));
        } catch (RuntimeException re) {
            logger.error("Rejected cancelling retirement item!", re);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(re.getMessage());
        } catch (Exception e) {
            logger.error("Failed to cancel retirement item!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to cancel retirement item!");
        }
    }

    @GetMapping("/{cropId}/overview")
    public ResponseEntity<RetireItemBrief> getItemOverview(@RequestHeader("cropId") String curUserCropId,
                                                           @PathVariable String cropId) {
        try {
            Optional<RetireItem> request = itemService.getLatestRequest(cropId, true);
            if (request.isPresent()) {
                LocalDate today = LocalDate.now();
                return ResponseEntity.ok(request.get().toItemBrief(today));
            } else {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
            }
        } catch (Exception e) {
            logger.error("Failed to retrieve request overview!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @GetMapping("/{itemId}/details")
    public ResponseEntity<RetireItemDetails> getItemDetails(
        @RequestHeader("cropId") String curUserCropId,
        @PathVariable Integer itemId, @RequestParam String role) {
        try {
            Optional<RetireItem> request = itemService.getRequestById(itemId);
            if (request.isPresent()) {
                // check access to the request
                if (!isItemAccessible(curUserCropId, request.get(), role)) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(null);
                }
                
                RetireItemDetails details = new RetireItemDetails();
                details.setBrief(request.get().toItemBrief(LocalDate.now()));
                details.setLeaveTriggered(request.get().getLeaveRequest() != null);
                itemService.fillExecutionDetails(request.get(), details, role);
                
                return ResponseEntity.ok(details);
            } else {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
            }
        } catch (Exception e) {
            logger.error("Failed to retrieve request details!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @GetMapping("/{itemId}/candidates")
    public ResponseEntity<List<LocalDate>> getActualRetireCandidateDates(@PathVariable Integer itemId) {
        try {
            Optional<RetireItem> request = itemService.getRequestById(itemId);
            if (request.isPresent()) {
                return ResponseEntity.ok(itemService.getActualDateCandidates(request.get()));
            } else {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
            }
        } catch (Exception e) {
            logger.error("Failed to retrieve actual retire date candidates!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    // Runs the retirement bot's advance logic for one item on demand, so an item whose next milestone
    // just became due does not have to wait for the next scheduled bot run.
    @PostMapping("/{itemId}/scan")
    public ResponseEntity<Boolean> scanItem(
        @RequestHeader("cropId") String curUserCropId,
        @PathVariable Integer itemId, @RequestParam String role) {
        try {
            Optional<RetireItem> request = itemService.getRequestById(itemId);
            if (request.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
            }
            if (!isItemAccessible(curUserCropId, request.get(), role)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(null);
            }
            return ResponseEntity.ok(triggerService.advanceItem(itemId));
        } catch (Exception e) {
            logger.error("Failed to scan retirement item!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    // Manual recovery for an item whose leaving-request generation failed inside LeaveTrigger: the
    // admin is notified by mail and re-runs the generation from the item page. A rejection comes back
    // as 404 carrying the reason so the page can show it verbatim (the PUT /retire/items convention).
    @PostMapping("/{itemId}/leaving")
    public ResponseEntity<String> generateLeavingRequest(
        @RequestHeader("cropId") String curUserCropId,
        @PathVariable Integer itemId, @RequestParam String role) {
        try {
            Optional<RetireItem> request = itemService.getRequestById(itemId);
            if (request.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
            }
            if (!isItemAccessible(curUserCropId, request.get(), role)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(null);
            }
            return ResponseEntity.ok(triggerService.generateLeavingRequest(itemId));
        } catch (RuntimeException re) {
            logger.error("Rejected generating the leaving request!", re);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(re.getMessage());
        } catch (Exception e) {
            logger.error("Failed to generate the leaving request!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to generate the leaving request!");
        }
    }

    // Admin override of the actual retirement date once one has been submitted — including while the
    // RetirementDateConfirm approval task is still pending. Mirrors the PUT /retire/items contract: a
    // rejection comes back as 404 carrying the reason.
    @PatchMapping("/{id}/actual-date")
    public ResponseEntity<String> correctActualDate(
        @RequestHeader String cropId,
        @RequestParam(required = false) String role,
        @PathVariable Integer id,
        @RequestBody RetireItemCorrectionBean bean) {
        if (!RoleUtil.isAdminFamily(RoleUtil.stripModulePrefix(role))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(null);
        }
        try {
            List<RegionGroup> userGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);
            return ResponseEntity.ok(triggerService.correctActualDate(cropId.toUpperCase(), userGroups, id,
                    bean.getActualRetireDate()));
        } catch (RuntimeException re) {
            logger.error("Rejected correcting the actual retire date!", re);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(re.getMessage());
        } catch (Exception e) {
            logger.error("Failed to correct the actual retire date!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    "Failed to correct the actual retire date!");
        }
    }

    // Admin correction of the recorded Fesco review decision. Same contract as correctActualDate.
    @PatchMapping("/{id}/fesco-result")
    public ResponseEntity<String> correctFescoResult(
        @RequestHeader String cropId,
        @RequestParam(required = false) String role,
        @PathVariable Integer id,
        @RequestBody RetireItemCorrectionBean bean) {
        if (!RoleUtil.isAdminFamily(RoleUtil.stripModulePrefix(role))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(null);
        }
        try {
            List<RegionGroup> userGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);
            return ResponseEntity.ok(triggerService.correctFescoResult(cropId.toUpperCase(), userGroups, id,
                    bean.getFescoReviewResult(), bean.getComment()));
        } catch (RuntimeException re) {
            logger.error("Rejected correcting the Fesco review result!", re);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(re.getMessage());
        } catch (Exception e) {
            logger.error("Failed to correct the Fesco review result!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    "Failed to correct the Fesco review result!");
        }
    }

    private boolean isItemAccessible(String curUserCropId, RetireItem item, String role) {
        if (role.equalsIgnoreCase("employee")) {
            // an employee may only reach their own retirement
            return curUserCropId.equalsIgnoreCase(item.getSource().getEmployee().getCropId());
        }
        if (role.equalsIgnoreCase("manager")) {
            // a manager may only reach the retirements of the employees in his line
            return curUserCropId.equalsIgnoreCase(item.getSource().getEmployee().getLineManagerCropId());
        }
        if (RoleUtil.isAdminFamily(role)) {
            return true;
        }
        // requesting as a support team member, who needs retire access to the employee
        return groupService.hasRetireAccessToEmployee(curUserCropId, item.getSource().getEmployee());
    }
}
