package com.ericsson.leaving.api.services;

import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import com.ericsson.leaving.api.models.retire.RetireItemCreateBean;

import org.activiti.api.task.model.Task;

import java.sql.Date;
import java.util.List;

public interface RetirementTriggerService {
    List<RetireSource> getQueuedSources();
    List<RetireItem> getActiveItems();
    boolean triggerSource(RetireSource source);
    boolean advanceItem(RetireItem item);
    boolean advanceItem(String instanceId);
    boolean advanceItem(Integer itemId);

    // Admin recovery action: re-runs the leave-request generation for an item whose automatic
    // generation failed inside LeaveTrigger. Returns the employee's crop id, or throws with a
    // rejection reason like createItem.
    String generateLeavingRequest(Integer itemId);

    // Admin-created milestone: validates the source against the caller's region groups, persists the
    // item and starts its first workflow step. Returns the new item's id, or throws a RuntimeException
    // carrying a human-readable rejection reason (the PUT /requests convention).
    String createItem(String operator, List<RegionGroup> groups, RetireItemCreateBean bean);

    // Admin soft-delete: marks the item cancelled and deletes every Activiti process still running
    // under it, so no approval task outlives the item. The parent source is left untouched. Returns the
    // employee's crop id, or throws with a rejection reason like createItem.
    String cancelItem(String operator, List<RegionGroup> groups, Integer itemId, String reason);

    // Admin on-behalf submission: resolves a retirement task without the candidate-visibility filter
    // that hides it from admins, verifies it belongs to an item inside the operator's region groups and
    // claims it under the operator's name when unassigned. Returns the task ready for completion, or
    // throws with a rejection reason like createItem.
    Task prepareAdminCompletion(String operator, List<RegionGroup> groups, String taskId);

    // Admin correction of the actual retirement date after the RetirementDateConfirm step has finished:
    // updates the item, syncs an already-generated leaving request, records an audit comment on the
    // confirmation step and lets the state machine catch up with the new due dates. Throws with a
    // rejection reason like createItem.
    String correctActualDate(String operator, List<RegionGroup> groups, Integer itemId, Date actualRetireDate);

    // Admin correction of the recorded Fesco review decision: the review process has ended either way,
    // so only the RetireItem record and an audit comment on the review step change. Throws with a
    // rejection reason like createItem.
    String correctFescoResult(String operator, List<RegionGroup> groups, Integer itemId, String result,
                              String comment);
}
