package com.ericsson.leaving.api.services.utils;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.activiti.engine.delegate.DelegateExecution;
import org.activiti.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.ericsson.leaving.api.models.MailPayload;
import com.ericsson.leaving.api.models.RequestCreateBean;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.RequestInfo;
import com.ericsson.leaving.api.models.jpa.TeamInfo;
import com.ericsson.leaving.api.models.jpa.TeamUser;
import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import com.ericsson.leaving.api.services.ContactService;
import com.ericsson.leaving.api.services.ContentService;
import com.ericsson.leaving.api.services.RequestService;
import com.ericsson.leaving.api.services.RetireItemService;

@Service("leaveTrigger")
public class LeaveTrigger implements JavaDelegate {
    private final Logger logger = LoggerFactory.getLogger(LeaveTrigger.class);

    private final RetireItemService retireService;
    private final RequestService leaveService;
    private final ContactService contactService;
    private final ContentService contentService;
    private final MailDelegate mailDelegate;

    private final String leaveReason;

    public LeaveTrigger(RetireItemService retireService, RequestService leaveService,
                       ContactService contactService, ContentService contentService,
                       MailDelegate mailDelegate,
                       @Value("${retirement.leave.reason}") String leaveReason) {
        this.retireService = retireService;
        this.leaveService = leaveService;
        this.contactService = contactService;
        this.contentService = contentService;
        this.mailDelegate = mailDelegate;

        this.leaveReason = leaveReason;
    }

    @Override
    public void execute(DelegateExecution execution) {
        String instanceId = execution.getProcessInstanceId();
        Optional<RetireItem> request = retireService.findRequestByInstanceId(instanceId);
        if (request.isEmpty()) {
            logger.error("No retirement item found for process instance {}, cannot generate the leaving request.",
                         instanceId);
            // Without an item there is nothing the admin "Generate" action could recover, so the mail
            // is the only recovery path.
            notifyAdmin("Retirement leaving request generation failed - process instance " + instanceId,
                        "Retirement process instance " + instanceId + " has no retirement item behind it, "
                            + "so the leaving request was never generated.", null);
        } else {
            try {
                generateLeavingRequest(request.get());
            } catch (Exception e) {
                logger.error("Failed to initiate the leaving request for retirement item id={}.",
                             request.get().getId(), e);
                notifyAdmin("Retirement leaving request generation failed - "
                                + employeeCropId(request.get()),
                            describe(request.get()), e);
            }
        }
    }

    // Shared by the Activiti delegate and the admin "Generate" action (RetirementTriggerService.
    // generateLeavingRequest). Throws with the reason on failure: the delegate mails the admins,
    // while the admin action surfaces the message in the UI and deliberately sends no mail.
    public void generateLeavingRequest(RetireItem item) {
        try {
            RetireSource curSource = item.getSource();
            EmployeePI curEmployee = curSource.getEmployee();

            RequestCreateBean createBean = new RequestCreateBean();
            createBean.setCropId(curEmployee.getCropId());
            createBean.setEmployeeNumber(curEmployee.getEmployeeNumber());
            createBean.setLineManager(curEmployee.getLineManagerCropId());
            createBean.setName(curEmployee.getCropName());
            createBean.setLegalEntity(curEmployee.getCompany());
            createBean.setContractType(curSource.getContractType());
            createBean.setLeavingReason(leaveReason);
            createBean.setCity(curEmployee.getCity());
            createBean.setLastWorkingDate(item.getActualRetireDate());
            createBean.setNoticeDate(Timestamp.valueOf(LocalDateTime.now()));
//            throw new RuntimeException("simulated outage: leaving request service unavailable");
            RequestInfo leaving = leaveService.createRequest("RetireBot", createBean, true);
            retireService.setLeavingRequest(item, leaving);
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate the leaving request: " + e.getMessage(), e);
        }
    }

    private String employeeCropId(RetireItem item) {
        EmployeePI employee = item.getSource() != null ? item.getSource().getEmployee() : null;
        return employee != null ? employee.getCropId() : "item " + item.getId();
    }

    private String describe(RetireItem item) {
        return "Retirement item id=" + item.getId() + " of employee " + employeeCropId(item)
            + " completed but its leaving request could not be generated. It can be re-generated "
            + "from the retirement item page.";
    }

    // Admin notification rides the NATS mail queue: MailDelegate parks the payload and MailQueueBot
    // drains it when the broker is unavailable, so a mail outage does not lose the alert.
    private void notifyAdmin(String subject, String details, Exception cause) {
        try {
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
            if (adminMails.isEmpty()) {
                logger.error("No admin mailbox resolved, cannot notify about the leaving request failure. {}", details);
                return;
            }
            String body = contentService.getErrorTemplate(details, getMessageStack(cause));
            mailDelegate.publishNatsMessage(new MailPayload(subject, adminMails, null, body));
        } catch (Exception e) {
            // Notification is a side-effect: it must neither mask the original failure nor, when running
            // inside the Activiti delegate, take the process step down with it.
            logger.error("Failed to notify the admins about a leaving request failure. {}", details, e);
        }
    }

    private String getMessageStack(Throwable e) {
        if (e == null) {
            return "No further error detail available.";
        }
        StringBuilder builder = new StringBuilder("<br/>");
        builder.append(e.getMessage());
        if (e.getCause() != null) {
            builder.append(getMessageStack(e.getCause()));
        }
        return builder.toString();
    }
}
