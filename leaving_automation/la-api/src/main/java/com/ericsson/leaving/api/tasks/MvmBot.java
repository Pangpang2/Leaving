package com.ericsson.leaving.api.tasks;

import com.ericsson.leaving.api.models.MvmSchedule;
import com.ericsson.leaving.api.security.JwtFilter;
import com.ericsson.leaving.api.services.ContactService;
import com.ericsson.leaving.api.services.ContentService;
import com.ericsson.leaving.api.services.RequestService;
import com.ericsson.leaving.api.services.utils.RESTUtil;
import com.ericsson.leaving.api.tasks.callables.MvmCheckCallable;
import org.activiti.api.task.model.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

@Component
public class MvmBot {
    private static final Logger logger = LoggerFactory.getLogger(MvmBot.class);

    @Autowired
    private RequestService requestService;

    @Autowired
    private ContactService contactService;

    @Autowired
    private ContentService contentService;

    @Autowired
    private RESTUtil restUtil;

    @Autowired
    private JwtFilter filter;

    // Disable this job as MVM service has retired (2026-11-01)
    // @Scheduled(fixedRateString = "${mvm.interval.millisecs}")
    public void scheduledScan() {
        filter.signInActiviti("MVMBot");
        List<MvmSchedule> schedules = getMvmSchedules();
        if (schedules.isEmpty()) {
            logger.info("Zero schedules found for this run, exit now.");
            return;
        }

        ExecutorService es = Executors.newFixedThreadPool(5);
        List<Future<Boolean>> tasks = new ArrayList<>();
        for (MvmSchedule schedule : schedules) {
            tasks.add(es.submit(new MvmCheckCallable(schedule, requestService, contactService,
                    contentService, restUtil, filter)));
        }

        // wait for tasks to complete, and check for errors
        boolean succeeded = waitForTasks(tasks);
        es.shutdown();

        if (succeeded) {
            logger.info("All scheduled checks are completed successfully.");
        } else {
            logger.info("Some scheduled checks failed, please check the execution log above.");
        }
    }

    private List<MvmSchedule> getMvmSchedules() {
        List<MvmSchedule> results = new ArrayList<>();
        for (Task task : requestService.getAssignedTasks("MVMBot")) {
            Map<String, Object> params = requestService.getProcessVariables(task.getProcessInstanceId());
            MvmSchedule schedule = new MvmSchedule();
            schedule.setTaskId(task.getId());
            if (params.containsKey("type")) {
                schedule.setCheckType((String) params.get("type"));
            }
            if (params.containsKey("mvmTarget")) {
                schedule.setEmployeeCropId((String) params.get("mvmTarget"));
            }
            if (params.containsKey("failures")) {
                schedule.setFailureCount((Integer) params.get("failures"));
            } else {
                schedule.setFailureCount(0);
            }
            if (params.containsKey("noticeDate")) {
                schedule.setNoticedDate((Date) params.get("noticeDate"));
            }
            results.add(schedule);
        }
        return results;
    }

    private boolean waitForTasks(List<Future<Boolean>> tasks) {
        boolean succeeded = true;
        while (!tasks.isEmpty()) {
            Iterator<Future<Boolean>> it = tasks.iterator();
            while (it.hasNext()) {
                Future<Boolean> current = it.next();
                try {
                    current.get();
                } catch (Exception e) {
                    logger.error("Failed to run MVM check", e);
                    succeeded = false;
                } finally {
                    it.remove();
                }
            }
        }
        return succeeded;
    }
}
