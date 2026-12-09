package com.ericsson.leaving.api.tasks;

import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import com.ericsson.leaving.api.services.RetirementTriggerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RetirementTriggerBot {
    private final Logger logger = LoggerFactory.getLogger(RetirementTriggerBot.class);

    private final RetirementTriggerService retirementTriggerService;

    public RetirementTriggerBot(RetirementTriggerService retirementTriggerService) {
        this.retirementTriggerService = retirementTriggerService;
    }

    // The loop lives here, outside any transaction: each triggerSource call crosses the service
    // proxy and gets its own transaction, so one failing source never rolls back the whole batch.
    @Scheduled(cron = "${retirement.trigger.source}")
    public void scheduledScan() {
        try {
            List<RetireSource> sources = retirementTriggerService.getQueuedSources();
            if (sources.isEmpty()) {
                logger.info("No pending retirement source found for this run, exit now.");
                return;
            }

            int triggered = 0;
            int failed = 0;
            for (RetireSource source : sources) {
                try {
                    if (retirementTriggerService.triggerSource(source)) {
                        triggered++;
                    }
                } catch (Exception e) {
                    failed++;
                    logger.error("Failed to process retirement source id={}", source.getId(), e);
                }
            }
            logger.info("Retirement scan completed. triggered={}, failed={}, scanned={}.",
                    triggered, failed, sources.size());
        } catch (Exception e) {
            logger.error("Unexpected error", e);
        }
    }

    // Same per-item transaction shape as scheduledScan; advanceItem triggers the due milestone
    // or advances the state machine when the current execution has completed.
    @Scheduled(cron = "${retirement.trigger.items}")
    public void scheduledActualRetireDateScan() {
        try {
            List<RetireItem> items = retirementTriggerService.getActiveItems();
            if (items.isEmpty()) {
                logger.info("No retirement items with actual retire date for this run, exit now.");
                return;
            }

            int notified = 0;
            int failed = 0;
            for (RetireItem item : items) {
                try {
                    if (retirementTriggerService.advanceItem(item)) {
                        notified++;
                    }
                } catch (Exception e) {
                    failed++;
                    logger.error("Failed to process actual retirement notice for item id={}", item.getId(), e);
                }
            }
            logger.info("Actual retirement date scan completed. notified={}, failed={}, scanned={}.",
                    notified, failed, items.size());
        } catch (Exception e) {
            logger.error("Unexpected error", e);
        }
    }
}
