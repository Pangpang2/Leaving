package com.ericsson.leaving.api.tasks;

import com.ericsson.leaving.api.security.JwtFilter;
import com.ericsson.leaving.api.services.ContentService;
import com.ericsson.leaving.api.services.RequestService;
import com.ericsson.leaving.api.services.utils.GraphUtil;
import com.ericsson.leaving.api.tasks.callables.NoticeParseCallable;
import com.microsoft.graph.models.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.Future;

@Component
public class NoticeBot {
    private final Logger logger = LoggerFactory.getLogger(NoticeBot.class);

    @Autowired
    private RequestService requestService;
    @Autowired
    private ContentService contentService;
    @Autowired
    private GraphUtil graphUtil;
    @Autowired
    private JwtFilter filter;

    @Scheduled(fixedRateString = "${notice.interval.millisecs}")
    public void scheduledScan() {
        // check on necessary information
        String noticeSenderId = System.getenv("CPLA_NOTICE_SENDER");
        String noticeUserId = System.getenv("CPLA_NOTICE_USER");
        if (noticeSenderId == null || noticeUserId == null) {
            logger.error("Notice email sender or user is not set, skipping now!");
            return;
        }

        List<String> validSenders = new ArrayList<>();
        for (String sender : noticeSenderId.toLowerCase().split(",")) {
            validSenders.add(sender.trim());
        }

        // Read last sync time, then refresh it with current timestamp
        Timestamp lastSync = contentService.getLastNoticeCheck();
        if (lastSync == null) {
            lastSync = requestService.getLastRequestSyncTime();
        }
        contentService.updateLastNoticeCheck(new Timestamp(System.currentTimeMillis()));

        filter.signInActiviti("NoticeBot");
        try {
            // now let's read emails from Graph API
            List<Message> emails = graphUtil.getNoticeEmails(noticeUserId, lastSync);
            if (emails.isEmpty()) {
                logger.info("Zero notice email found for this run, exit now.");
                return;
            }

            boolean succeeded = true;
            for (Message msg : emails) {
                logger.info("Received email with id: {}", msg.id);
                // validate email sender
                String sender = null;
                if (msg.from != null && msg.from.emailAddress != null) {
                    sender = msg.from.emailAddress.address;
                } else if (msg.sender != null && msg.sender.emailAddress != null) {
                    sender = msg.sender.emailAddress.address;
                }
                if (sender == null || !validSenders.contains(sender.toLowerCase())) {
                    logger.warn("Get invalid sender ({}) from this mail, skipping now.", sender == null ? "null" : sender);
                    continue;
                }
                if (msg.body == null) {
                    logger.warn(String.format("[%s] Could not read body from this message, skipping now.", msg.id));
                } else {
                    succeeded = succeeded && (new NoticeParseCallable(msg, requestService)).call();
                }
            }

            if (succeeded) {
                logger.info("All scheduled checks are completed successfully.");
            } else {
                logger.info("Some scheduled checks failed, please check the execution log above.");
            }
        } catch (Exception e) {
            logger.error("Unexpected error", e);
            // if errors occurred, set the sync timestamp back to previous
            contentService.updateLastNoticeCheck(lastSync);
        }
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
                    logger.error("Failed to run NoticeEmail check", e);
                    succeeded = false;
                } finally {
                    it.remove();
                }
            }
        }
        return succeeded;
    }
}
