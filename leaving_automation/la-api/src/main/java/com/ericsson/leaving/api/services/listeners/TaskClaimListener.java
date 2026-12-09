package com.ericsson.leaving.api.services.listeners;

import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.services.MemberService;
import org.activiti.engine.ProcessEngines;
import org.activiti.engine.RuntimeService;
import org.activiti.engine.TaskService;
import org.activiti.engine.delegate.DelegateTask;
import org.activiti.engine.delegate.TaskListener;
import org.activiti.engine.task.IdentityLink;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class TaskClaimListener implements TaskListener {
    private final Logger logger = LoggerFactory.getLogger(TaskClaimListener.class);

    private final static String CANDIDATE_USERS="CandidateUsers";

    private final static List<String> REMIND_TASK_LIST = Arrays.asList(
            "Fesco Check Pension" , "Fesco Check WorkInjury"
    );

    @Autowired
    private TaskService taskService;

    @Autowired
    private MemberService memberService;


    @Override
    public void notify(DelegateTask delegateTask) {
        StringBuilder emailBuilder = new StringBuilder();
        delegateTask.getCandidates().stream()
                .filter(link -> "candidate".equalsIgnoreCase(link.getType())) // only care about candidate users or group
                .forEach(link ->{
                    // read teamMail if this is a candidate group
                    readCandidateGroup(delegateTask, link, emailBuilder);
                    // read email from moduleContact if this is a candidate users
                    if (emailBuilder.isEmpty()){
                        readCandidateUsers(delegateTask, emailBuilder);
                    }
                });
        if (emailBuilder.isEmpty()) {
            logger.warn("Unable to find any support email");
        } else {
            // remove the last comma
            emailBuilder.deleteCharAt(emailBuilder.length() - 1);
            delegateTask.setVariable("supportMail",emailBuilder.toString());
        }

        // send notice mail
        sendTaskNoticeMail(delegateTask, emailBuilder);

        // complete remind task
        autoCompleteTask(delegateTask);
    }

    private void autoCompleteTask(DelegateTask delegateTask) {
        // complete remind task
        String taskName = delegateTask.getName();
        taskName = taskName.substring("Support: ".length());
        if (REMIND_TASK_LIST.contains(taskName)){
            try{
                taskService.complete(delegateTask.getId());
                logger.info(taskName + " auto completed by listener");
            }catch (Exception e){
                logger.error(taskName + " auto completed failed!" , e);
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            }
        }
    }

    private void sendTaskNoticeMail(DelegateTask delegateTask, StringBuilder emailBuilder) {
        String taskName = delegateTask.getName();
        if (taskName.equalsIgnoreCase("Support: Manager Check Pending Leave")) {
            // skip manager task notice for Pending Leave module,
            // since he will also receive the rejection notification
            return;
        }
        if (emailBuilder.isEmpty()){
            if (StringUtils.isNotEmpty(taskName) &&
                    taskName.toLowerCase(Locale.ENGLISH).startsWith("support")){
                // retrieve managerMail
                String managerMail = delegateTask.getVariable("managerMail", String.class);
                if (StringUtils.isNotEmpty(managerMail)){
                    emailBuilder.append(managerMail);
                }else {
                    logger.warn("Unable to find any support email");
                    return;
                }
            }else {
                logger.warn("This task : "+taskName+" is not a approve task.");
                return;
            }
        }
        try{
            Map<String, Object> variables = new HashMap<>();
            variables.put("supportEmail", emailBuilder.toString());
            variables.put("template", delegateTask.getVariable("taskNoticeTemplate"));
            variables.put("subject", "Request submitted - " + delegateTask.getVariable("name"));

            ExecutorService es = Executors.newFixedThreadPool(5);
            es.execute(new Runnable() {
                @Override
                public void run() {
                    try{
                        RuntimeService runtimeService = ProcessEngines.getDefaultProcessEngine().getRuntimeService();
                        runtimeService.startProcessInstanceByKey("TaskNotice", variables);
                        logger.info("Notice email sent for task: {}", taskName);
                    }catch (Exception e){
                        logger.error("Send Task Notice Mail failed!",e);
                    }
                }
            });

            es.shutdown();

        }catch (Exception ae){
            logger.error("Failed to send TaskNotice email!", ae);
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        }
    }

    private void readCandidateGroup(DelegateTask delegateTask, IdentityLink link, StringBuilder emailBuilder) {
        if (StringUtils.isNotEmpty(link.getGroupId())) {
            String groupVar = delegateTask.getVariable("candidateGroup", String.class);
            String[] candidateGroups = (groupVar == null) ? new String[] {} : groupVar.split(",");
            String teamVar = delegateTask.getVariable("teamEmail", String.class);
            String[] teamEmails = (teamVar == null) ? new String[] {} : teamVar.split(",");
            for (int i = 0; i < candidateGroups.length; i++) {
                if (candidateGroups[i].equalsIgnoreCase(link.getGroupId()) && teamEmails.length > i){
                    emailBuilder.append(teamEmails[i]).append(",");
                }
            }
        }
    }

    private void readCandidateUsers(DelegateTask delegateTask, StringBuilder emailBuilder) {
        Set<String> variableNames  = delegateTask.getVariableNames();
        Optional<String> varName = variableNames.stream()
                .filter(str -> str.endsWith(CANDIDATE_USERS))
                .findFirst();
        varName.ifPresent(name -> {
            String candidateUsers = delegateTask.getVariable(name, String.class);
            if (StringUtils.isNotEmpty(candidateUsers)) {
                emailBuilder.append(candidateUsers).append(",");
            }
        });
    }

}
