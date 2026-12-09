package com.ericsson.leaving.api.tasks.callables;

import com.ericsson.leaving.api.models.MvmSchedule;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.TeamInfo;
import com.ericsson.leaving.api.models.jpa.TeamUser;
import com.ericsson.leaving.api.models.mvm.MvmResponse;
import com.ericsson.leaving.api.models.mvm.MvmSO;
import com.ericsson.leaving.api.security.JwtFilter;
import com.ericsson.leaving.api.services.ContactService;
import com.ericsson.leaving.api.services.ContentService;
import com.ericsson.leaving.api.services.RequestService;
import com.ericsson.leaving.api.services.utils.RESTUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.activiti.api.task.model.Task;
import org.activiti.engine.ActivitiException;
import org.activiti.engine.ProcessEngines;
import org.activiti.engine.RuntimeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.util.Pair;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MvmCheckCallable implements Callable<Boolean> {

    private final Logger logger = LoggerFactory.getLogger(MvmCheckCallable.class);

    private final List<String> expectedSimOnlyStatus = Arrays.asList("To be Terminated", "Terminated");
    private final MvmSchedule schedule;
    private final RequestService requestService;
    private final ContactService contactService;
    private final ContentService contentService;
    private final RESTUtil restUtil;
    private final JwtFilter jwtFilter;
    private final ObjectMapper mapper = new ObjectMapper();

    public MvmCheckCallable(MvmSchedule schedule, RequestService requestService, ContactService contactService,
                            ContentService contentService, RESTUtil restUtil, JwtFilter jwtFilter) {
        this.schedule = schedule;
        this.requestService = requestService;
        this.contactService = contactService;
        this.contentService = contentService;
        this.restUtil = restUtil;
        this.jwtFilter = jwtFilter;
    }

    @Override
    public Boolean call() {
        try {
            jwtFilter.signInActiviti("MVMBot");

            logger.info("Calling MVM API with payload: " + mapper.writeValueAsString(this.schedule));
            Pair<Integer, MvmResponse> response = restUtil.getMvmResponse(this.schedule.getCheckType(),
                    this.schedule.getEmployeeCropId());
            if (response.getFirst() != 200) {
                onRequestError("MVM-API call failed for SIM-ONLY check. EID: " + this.schedule.getEmployeeCropId() +
                        "; Response Code: " + response.getFirst());
                return false;
            } else if (!response.getSecond().getStatus().equalsIgnoreCase("1000")) {
                onRequestError("MVM-API call failed for SIM-ONLY check. EID: " + this.schedule.getEmployeeCropId() +
                        "; Status: " + response.getSecond().getStatus() +
                        "; Message: " + response.getSecond().getMessage());
                return false;
            }

            // the API call is a success, reset failure count now
            Optional<Task> task = requestService.getTaskByID(this.schedule.getTaskId());
            if (this.schedule.getFailureCount() != 0) {
                Map<String, Object> resetParams = new HashMap<>();
                resetParams.put("failures", 0);
                task.ifPresent(t -> requestService.updateTask(t, resetParams, null, false));
            }

            // perform the actual check now
            switch (this.schedule.getCheckType()) {
                case "1":  // SIM-ONLY check
                    checkSimOnly(task, response.getSecond().getResult().getSimResults());
                    break;
                case "2":  // MDP check
                    logger.info(mapper.writeValueAsString(response));
                    if (response.getSecond().getResult().getMdpResults().isEmpty() ||
                            response.getSecond().getResult().getMdpResults().get(0) == null) {
                        // expected no data found, approve the task now
                        Map<String, Object> params = new HashMap<>();
                        params.put("response", "approve");
                        task.ifPresent(t -> requestService.updateTask(t, params,
                                "MVM API return empty list of MDP results.", true));
                    }
                    break;
                default:
                    logger.warn(String.format("Unknown checking type: %s", this.schedule.getCheckType()));
                    break;
            }
            return true;
        } catch (Exception e) {
            onRequestError(e.getMessage());
            return false;
        }
    }

    private void checkSimOnly(Optional<Task> task, List<MvmSO> records) {
        if (records.isEmpty() || records.get(0) == null) {
            logger.info(String.format("- [%s] all cards have been transferred to others",
                    this.schedule.getEmployeeCropId()));
            Map<String, Object> params = new HashMap<>();
            params.put("simOnlyStatus", "transfer");
            task.ifPresent(t -> requestService.updateTask(t, params, "All cards transferred", true));
        } else {
            boolean readyToSubmit = true;
            for (MvmSO record : records) {
                if (!expectedSimOnlyStatus.contains(record.getStatus())) {
                    logger.info(String.format("- [%s] found SIM-ONLY record with status '%s'",
                            this.schedule.getEmployeeCropId(), record.getStatus()));
                    readyToSubmit = false;
                    break;
                }
            }
            if (readyToSubmit) {
                // expected status found, approve the task now
                logger.info(String.format("- [%s] All cards are ready for termination review",
                        this.schedule.getEmployeeCropId()));
                Map<String, Object> params = new HashMap<>();
                params.put("simOnlyStatus", "delete");
                task.ifPresent(t -> requestService.updateTask(t, params, "Cards are ready to be terminated", true));
            }
        }
    }

    private void onRequestError(String errorMessage) {
        logger.error("MVM request error: {}", errorMessage);

        Map<String, Object> params = new HashMap<>();
        // send email to admins if necessary
        Calendar yesterday = Calendar.getInstance();
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        String comment;
        int failures = this.schedule.getFailureCount() + 1;
        params.put("failures", failures);
        if (failures >= 3 && (this.schedule.getNoticedDate() == null || this.schedule.getNoticedDate().before(yesterday.getTime()))) {
            // send mvm failure notice
            sendFailureNotice(errorMessage);
            params.put("noticeDate", Calendar.getInstance().getTime());
            comment = "MVM API request failed";
        } else {
            comment = null;
        }
        Optional<Task> task = requestService.getTaskByID(this.schedule.getTaskId());
        task.ifPresent(t -> requestService.updateTask(t, params, comment, false));
    }

    private void sendFailureNotice(String errorMessage) {
        logger.info("Sending MVM failure notice");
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
            String mailBody = contentService.getMvmFailureNotice(
                    this.schedule.getEmployeeCropId(),
                    this.schedule.getCheckType().equalsIgnoreCase("1") ? "SIM-ONLY" : "MDP",
                    errorMessage);
            logger.info(mailBody);

            Map<String, Object> variables = new HashMap<>();
            variables.put("adminMail", String.join(",", adminMails));
            variables.put("errorTemplate", mailBody);

            ExecutorService es = Executors.newFixedThreadPool(5);
            es.execute(() -> {
                try{
                    RuntimeService runtimeService = ProcessEngines.getDefaultProcessEngine().getRuntimeService();
                    runtimeService.startProcessInstanceByKey("MvmFailure", variables);
                }catch (Exception e){
                    logger.error("Send MVM failure mail failed!",e);
                }
            });

            es.shutdown();
        } catch (ActivitiException ae) {
            logger.error("Failed to send MVM failure mail!", ae);
        }
    }
}
