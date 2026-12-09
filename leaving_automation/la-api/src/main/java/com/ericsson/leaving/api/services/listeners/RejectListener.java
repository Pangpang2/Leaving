package com.ericsson.leaving.api.services.listeners;

import org.activiti.engine.delegate.DelegateExecution;
import org.activiti.engine.delegate.ExecutionListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class RejectListener implements ExecutionListener {
    private final Logger logger = LoggerFactory.getLogger(RejectListener.class);

    @Override
    public void notify(DelegateExecution execution) {
        // to inject reject comment into the sending email
        String emailTemplate = execution.getVariable("rejectTemplate", String.class);
        String rejectComment = execution.getVariable("comment", String.class);
        execution.setVariable("rejectNotice", emailTemplate.replace("rejectComment", rejectComment));
        logger.info("Reject notice has been updated with comment.");
    }
}
