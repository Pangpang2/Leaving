package com.ericsson.leaving.api.services;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.activiti.api.task.model.Task;

import com.ericsson.leaving.api.models.MailPayload;
import com.ericsson.leaving.api.models.jpa.RequestInfo;
import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.retire.RetireItemDetails;
import com.ericsson.leaving.api.models.retire.RetireItemSearchBean;

public interface RetireItemService {
    Optional<RetireItem> getRequestById(Integer itemId);
    Optional<RetireItem> getLatestRequest(String cropId, Boolean activeOnly);
    List<RetireItem> getRequests(String curUser, RetireItemSearchBean bean, List<Task> tasks);
    Integer getRequestHandleStatus(RetireItem request, String role, List<Task> tasks);
    List<Task> getAssignedTasks(String assignee);
    void fillExecutionDetails(RetireItem request, RetireItemDetails bean, String role);
    List<LocalDate> getActualDateCandidates(RetireItem request);
    Optional<RetireItem> findRequestByInstanceId(String instanceId);
    void setActualDate(String instanceId, LocalDate actualDate);
    void setFescoReviewResult(String instanceId, String result);
    boolean isProcessFinished(String instanceId);
    void setLeavingRequest(RetireItem request, RequestInfo leaving);
    boolean checkItemStatus(String instanceId);
    boolean checkItemStatus(RetireItem request);
    void recordNoticeDelivered(MailPayload payload, Boolean isFailed, Integer retryCount);
}
