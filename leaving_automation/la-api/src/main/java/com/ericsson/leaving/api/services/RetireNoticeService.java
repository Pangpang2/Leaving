package com.ericsson.leaving.api.services;

import java.util.List;

import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.retirement.RetireExecution;
import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.jpa.retirement.RetireNoticeRule;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import com.ericsson.leaving.api.models.jpa.retirement.RetireWorkflowDef;

/**
 * Sends the mails configured in LA_RETIRE_NOTICE_RULES for one execution of a retirement step and
 * records the intent to notify in LA_RETIRE_NOTICE_LOGS. Shared by the trigger, which sends the rules
 * when a step starts, and by the item status check, which re-sends the rules that never produced a log.
 */
public interface RetireNoticeService {
    void applyNoticeRules(RetireItem item, RetireWorkflowDef def, RegionGroup group, RetireExecution execution);
    boolean resendRules(RetireItem item, RegionGroup group, RetireExecution execution, List<RetireNoticeRule> rules);
    // One-off informational mail after an admin override of the value a step recorded: the audience is the
    // union of the audiences the def's notice rules address, but the body comes from the correction
    // template instead of the rules' own. Pure notification - no process is re-run and no step is gated.
    void sendCorrectionNotice(RetireItem item, RetireWorkflowDef def, RegionGroup group,
                              RetireExecution execution, String templateKey, String subject);
    // Part of the contract because a triggered step also needs the address for its managerMail process
    // variable, and resolving it is the same lookup the notice audiences go through.
    String lineManagerMail(RetireSource source);
    // The support-team address for the approverMail process variable that the reminder mail tasks in the
    // retirement BPMNs send to. Resolved by the same local/global rule as the notice audiences. Managers are
    // never part of it: the manager's own reminder rides managerMail, resolved from the PI record instead.
    // Empty when no support team can be addressed, which makes the mail task skip rather than fail.
    String approverMail(RetireItem item, RetireWorkflowDef def);
}
