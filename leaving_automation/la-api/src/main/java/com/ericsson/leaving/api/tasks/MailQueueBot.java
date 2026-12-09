package com.ericsson.leaving.api.tasks;

import com.ericsson.leaving.api.services.utils.MailDelegate;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MailQueueBot {
    private final MailDelegate mailDelegate;

    public MailQueueBot(MailDelegate mailDelegate) {
        this.mailDelegate = mailDelegate;
    }

    // Attempt to drain the pending queue.
    @Scheduled(fixedRateString = "${mail.queue.drain.interval.millisecs}")
    public void scheduledMailQueueDrain() {
        mailDelegate.drainPending();
    }
}
