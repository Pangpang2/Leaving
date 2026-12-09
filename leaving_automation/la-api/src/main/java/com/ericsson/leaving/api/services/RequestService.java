package com.ericsson.leaving.api.services;

import com.ericsson.leaving.api.models.ImportResultResponse;
import com.ericsson.leaving.api.models.RequestCheckItem;
import com.ericsson.leaving.api.models.RequestCreateBean;
import com.ericsson.leaving.api.models.RequestSearchBean;
import com.ericsson.leaving.api.models.jpa.*;
import org.activiti.api.task.model.Task;
import org.activiti.engine.task.Attachment;
import org.springframework.core.io.Resource;
import org.springframework.data.util.Pair;
import org.springframework.web.multipart.MultipartFile;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface RequestService {
    Map<String, String> getChecklistStatus(String curUser, Integer requestId);
    List<Attachment> getChecklistAttachments(Integer requestId);
    RequestInfo createRequest(String creator, RequestCreateBean bean, Boolean override);
    ImportResultResponse<String> importRequests(String operator, MultipartFile file) throws IOException;
    void sendNotificationEmail(RequestInfo request);
    void sendNotificationError(String request, Exception errorMessage);
    List<RequestInfo> getRequests(String curUser, RequestSearchBean bean, List<Task> tasks);
    Optional<RequestInfo> getLatestRequest(String cropId, Boolean activeOnly);
    Optional<RequestInfo> getRequestById(Integer requestId);
    Integer getRequestHandleStatus(RequestInfo request, String role, List<Task> tasks);
    int getCompletedItemCount(String curUser, RequestInfo request, Boolean related);
    Map<String, Object> getProcessVariables(String instanceId);
    void getModuleTaskStatus(RequestCheckItem checkItem, Boolean related);
    void getModuleTaskDetails(String role, String instanceId, Boolean attachment, RequestCheckItem checkItem);
    void startRequest(RequestInfo request);
    void submitRequest(RequestInfo request, String submitBy);
    void cancelRequest(RequestInfo request, String canceledBy);
    void completeRequest(RequestInfo request, String completedBy);
    void delegateRequest(RequestInfo request, EmployeePI delegateTo);
    Pair<String, Resource> exportChecklist(String curUser, Integer requestId);
    Optional<Task> getTaskByID(String taskId);
    List<Task> getAssignedTasks(String assignee);
    void claimTask(Task task, String assignee);
    boolean updateTask(Task task, Map<String, Object> params, String comment, Boolean complete);
    void addAttachment(String owner, String instanceId, MultipartFile attachment) throws IOException;
    Pair<String, Resource> getAttachment(String fileId) throws IOException;
    void removeAttachment(String fileId) throws FileNotFoundException;
    Timestamp getLastRequestSyncTime();
}
