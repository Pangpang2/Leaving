package com.ericsson.leaving.api.services.impl;

import com.ericsson.leaving.api.models.MailPayload;
import com.ericsson.leaving.api.models.enums.MessageTypeEnum;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.retirement.RetireExecution;
import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.jpa.retirement.RetireModule;
import com.ericsson.leaving.api.models.jpa.retirement.RetireNoticeLog;
import com.ericsson.leaving.api.models.jpa.retirement.RetireNoticeRule;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import com.ericsson.leaving.api.models.jpa.retirement.RetireTeam;
import com.ericsson.leaving.api.models.jpa.retirement.RetireWorkflowDef;
import com.ericsson.leaving.api.services.ContentService;
import com.ericsson.leaving.api.services.RetireNoticeService;
import com.ericsson.leaving.api.services.repo.EmployeeRepository;
import com.ericsson.leaving.api.services.repo.RetireModuleContactRepository;
import com.ericsson.leaving.api.services.repo.RetireNoticeLogRepository;
import com.ericsson.leaving.api.services.repo.RetireNoticeRuleRepository;
import com.ericsson.leaving.api.services.repo.RetireTeamRepository;
import com.ericsson.leaving.api.services.utils.MailDelegate;
import com.ericsson.leaving.api.services.utils.RoleUtil;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class RetireNoticeServiceImpl implements RetireNoticeService {
    private static final Logger logger = LoggerFactory.getLogger(RetireNoticeServiceImpl.class);

    private static final int NOTICE_TO_COLUMN_LENGTH = 256;
    // Audience roles in LA_RETIRE_NOTICE_RULES that are resolved from the employee instead of from LA_RETIRE_TEAM.
    private static final String ROLE_EMPLOYEE = "employee";
    private static final String ROLE_MANAGER = "manager";
    // A local team mails the module contacts named for the employee's legal entity and city rather than its mailbox.
    private static final String CONTACT_TYPE_LOCAL = "local";

    private final RetireNoticeLogRepository retireNoticeLogRepository;
    private final RetireNoticeRuleRepository retireNoticeRuleRepository;
    private final RetireTeamRepository retireTeamRepository;
    private final RetireModuleContactRepository retireModuleContactRepository;
    private final EmployeeRepository employeeRepository;
    private final ContentService contentService;
    private final MailDelegate mailDelegate;

    public RetireNoticeServiceImpl(RetireNoticeLogRepository retireNoticeLogRepository,
                                   RetireNoticeRuleRepository retireNoticeRuleRepository,
                                   RetireTeamRepository retireTeamRepository,
                                   RetireModuleContactRepository retireModuleContactRepository,
                                   EmployeeRepository employeeRepository,
                                   ContentService contentService,
                                   MailDelegate mailDelegate) {
        this.retireNoticeLogRepository = retireNoticeLogRepository;
        this.retireNoticeRuleRepository = retireNoticeRuleRepository;
        this.retireTeamRepository = retireTeamRepository;
        this.retireModuleContactRepository = retireModuleContactRepository;
        this.employeeRepository = employeeRepository;
        this.contentService = contentService;
        this.mailDelegate = mailDelegate;
    }

    // Notices are published to JetStream; throttling and retries are owned by the mail queue consumer.
    // LA_RETIRE_NOTICE_RULES is the single source of truth: a def without rules sends no mail.
    @Override
    public void applyNoticeRules(RetireItem item, RetireWorkflowDef def, RegionGroup group,
                                 RetireExecution execution) {
        List<RetireNoticeRule> rules = retireNoticeRuleRepository.findByWorkflowDef(def);
        if (rules.isEmpty()) {
            logger.warn("Workflow def {} has no notice rule configured, no mail sent for execution {}.",
                    def.getId(), execution.getId());
            return;
        }
        // Starting the step owns the outcome, so an unservable rule is logged and left out rather than
        // failing the whole audience.
        for (RetireNoticeRule rule : rules) {
            sendRule(item, group, execution, rule);
        }
    }

    // Recovery for a step whose notices are incomplete: without a log for every rule the item can never
    // leave its current state. Returns true when each given rule ended up enqueued and logged, which puts
    // the notice side in the same state applyNoticeRules leaves it in.
    @Override
    public boolean resendRules(RetireItem item, RegionGroup group, RetireExecution execution,
                               List<RetireNoticeRule> rules) {
        boolean complete = true;
        for (RetireNoticeRule rule : rules) {
            try {
                complete &= sendRule(item, group, execution, rule);
            } catch (Exception e) {
                // The rule stays without a log and the step is held back, but a broken template must not
                // take the other rules or the caller's transaction down with it.
                complete = false;
                logger.error("Failed to re-send notice rule id={} for execution {}.",
                        rule.getId(), execution.getId(), e);
            }
        }
        return complete;
    }

    // The correction mail replaces the per-rule template and subject with a single informational one, but
    // keeps the audiences the def's rules configure. It never gates a step, so an unservable audience is
    // logged and skipped rather than reported back.
    @Override
    public void sendCorrectionNotice(RetireItem item, RetireWorkflowDef def, RegionGroup group,
                                     RetireExecution execution, String templateKey, String subject) {
        String contentKey = StringUtils.trimToNull(templateKey);
        String mailSubject = StringUtils.trimToNull(subject);
        if (contentKey == null || mailSubject == null) {
            logger.warn("Correction notice for workflow def {} lacks templateKey or subject, skipping.", def.getId());
            return;
        }
        List<RetireNoticeRule> rules = retireNoticeRuleRepository.findByWorkflowDef(def);
        if (rules.isEmpty()) {
            logger.warn("Workflow def {} has no notice rule configured, no correction mail sent for execution {}.",
                    def.getId(), execution.getId());
            return;
        }
        Set<String> recipients = new LinkedHashSet<>();
        for (RetireNoticeRule rule : rules) {
            addMails(recipients, resolveRecipients(item.getSource(),
                    splitCsv(StringUtils.defaultString(rule.getRoles())), group, def.getModule()));
        }
        if (recipients.isEmpty()) {
            logger.warn("Correction notice on workflow def {} resolved no recipients for source id={}.",
                    def.getId(), item.getSource().getId());
            return;
        }

        String body = contentService.getRetirementNotice(contentKey, item, group);
        // A repeated correction must not be dropped by the broker's Nats-Msg-Id deduplication, so the bizRef
        // carries a timestamp suffix; recordNoticeDelivered strips it again to match the notice log.
        MailPayload mailPayload = new MailPayload(MessageTypeEnum.RETIRE_NOTICE,
                execution.getId() + ":" + contentKey + ":" + System.currentTimeMillis(),
                mailSubject, List.copyOf(recipients), null, body);
        mailDelegate.publishNatsMessage(mailPayload);

        // (execId, templateKey) is unique in LA_RETIRE_NOTICE_LOGS: a repeated correction refreshes the
        // existing row instead of adding one, and it is in flight again until delivery is confirmed.
        RetireNoticeLog noticeLog = retireNoticeLogRepository
                .findByExecutionIdAndTemplateKey(execution.getId(), contentKey)
                .orElseGet(RetireNoticeLog::new);
        noticeLog.setExecution(execution);
        noticeLog.setTemplateKey(contentKey);
        noticeLog.setSubject(mailSubject);
        noticeLog.setTo(StringUtils.abbreviate(String.join(",", recipients), NOTICE_TO_COLUMN_LENGTH));
        noticeLog.setError(false);
        noticeLog.setRetryCount(0);
        noticeLog.setSentTime(null);
        retireNoticeLogRepository.saveAndFlush(noticeLog);
    }

    // False when the rule cannot produce a notice log: incomplete configuration, or an audience that
    // resolves to nobody. Both are reported here and by allNoticesSent, so the step is held back until
    // the configuration or the employee data is fixed.
    private boolean sendRule(RetireItem item, RegionGroup group, RetireExecution execution,
                             RetireNoticeRule rule) {
        Integer defId = execution.getWorkflowDef().getId();
        String contentKey = StringUtils.trimToNull(rule.getTemplateKey());
        String subject = StringUtils.trimToNull(rule.getSubject());
        if (contentKey == null || subject == null) {
            logger.warn("Notice rule id={} on workflow def {} lacks templateKey or subject, skipping.",
                    rule.getId(), defId);
            return false;
        }
        List<String> recipients = resolveRecipients(item.getSource(), splitCsv(StringUtils.defaultString(rule.getRoles())),
                group, execution.getWorkflowDef().getModule());
        if (recipients.isEmpty()) {
            logger.warn("Notice rule id={} on workflow def {} resolved no recipients for source id={}.",
                    rule.getId(), defId, item.getSource().getId());
            return false;
        }
        enqueueAndLog(item, group, execution, contentKey, subject, recipients);
        return true;
    }

    // LA_RETIRE_NOTICE_LOGS records the intent to notify: sentTime stays null until MailQueueBot
    // confirms delivery and fills it together with error/retryCount. Until then the mail is in
    // flight in JetStream, matched by bizType + bizRef.
    private void enqueueAndLog(RetireItem item, RegionGroup group, RetireExecution execution,
                               String contentKey, String subject, List<String> recipients) {
        String body = contentService.getRetirementNotice(contentKey, item, group);
        // bizRef format for RETIRE_NOTICE: <execId>:<templateKey>, deduplicated by the broker's Nats-Msg-Id window.
        MailPayload mailPayload = new MailPayload(MessageTypeEnum.RETIRE_NOTICE,
                execution.getId() + ":" + contentKey, subject, recipients, null, body);
        mailDelegate.publishNatsMessage(mailPayload);

        RetireNoticeLog noticeLog = new RetireNoticeLog();
        noticeLog.setExecution(execution);
        noticeLog.setTemplateKey(contentKey);
        noticeLog.setSubject(subject);
        noticeLog.setTo(StringUtils.abbreviate(String.join(",", recipients), NOTICE_TO_COLUMN_LENGTH));
        noticeLog.setError(false);
        noticeLog.setRetryCount(0);
        retireNoticeLogRepository.saveAndFlush(noticeLog);
    }

    // Shared role resolution: employee/manager come from the PI record, everything else names a team in
    // LA_RETIRE_TEAM whose mailbox is resolved per its contactType.
    private List<String> resolveRecipients(RetireSource source, List<String> roles, RegionGroup group,
                                           RetireModule module) {
        Set<String> recipients = new LinkedHashSet<>();
        List<String> teamNames = new ArrayList<>();
        for (String role : roles) {
            if (ROLE_EMPLOYEE.equalsIgnoreCase(role)) {
                addMail(recipients, source.getEmployee().getCropEmail());
            } else if (ROLE_MANAGER.equalsIgnoreCase(role)) {
                addMail(recipients, lineManagerMail(source));
            } else {
                teamNames.add(role);
            }
        }
        if (!teamNames.isEmpty()) {
            for (RetireTeam team : retireTeamRepository.findByGroupAndTeamNames(group, teamNames)) {
                addMails(recipients, teamRecipients(team, module, source));
            }
        }
        return List.copyOf(recipients);
    }

    // A local team is staffed per legal entity and city, so its notice goes to the module contacts named for
    // this employee rather than to the shared mailbox. The mailbox is the fallback whenever that lookup comes
    // up empty, including a def with no module to look contacts up in.
    private List<String> teamRecipients(RetireTeam team, RetireModule module, RetireSource source) {
        if (module != null && CONTACT_TYPE_LOCAL.equalsIgnoreCase(team.getContactType())) {
            EmployeePI employee = source.getEmployee();
            List<String> contactMails = retireModuleContactRepository.findByModule(module).stream()
                    .filter(mc -> Objects.equals(mc.getUser().getTeam().getId(), team.getId()))
                    .filter(mc -> mc.getAuthEntity().getLegalEntity().getContent().equalsIgnoreCase(employee.getCompany()))
                    .filter(mc -> mc.getAuthEntity().getCity().getContent().equalsIgnoreCase(employee.getCity()))
                    .map(mc -> mc.getUser().getEmployee().getCropEmail())
                    .toList();
            if (!contactMails.isEmpty()) {
                return contactMails;
            }
            logger.info("Team {} is local but has no module contact for legal entity {} / city {}, "
                            + "falling back to the team mailbox.",
                    team.getTeamName(), employee.getCompany(), employee.getCity());
        }
        return splitCsv(StringUtils.defaultString(team.getTeamMail()));
    }

    private void addMails(Set<String> recipients, List<String> mails) {
        mails.forEach(mail -> addMail(recipients, mail));
    }

    // Read-only on purpose: MemberService.getEmployeeInfo would fall through to EGAD/LDAP and start persisting
    // employees in the middle of a nightly batch.
    @Override
    public String lineManagerMail(RetireSource source) {
        String managerCropId = source.getEmployee().getLineManagerCropId();
        if (StringUtils.isBlank(managerCropId)) {
            logger.warn("Retirement source id={} has no line manager configured, skipping the manager notice.",
                    source.getId());
            return null;
        }
        return employeeRepository.findByCropId(managerCropId)
                .map(EmployeePI::getCropEmail)
                .filter(StringUtils::isNotBlank)
                .orElseGet(() -> {
                    logger.warn("No mailbox resolved for line manager {} of retirement source id={}.",
                            managerCropId, source.getId());
                    return null;
                });
    }

    // The reminder mail tasks in the retirement BPMNs hang off the support user tasks (FBP approval, Fesco
    // review), so approverMail addresses the support teams that own the def's module and nobody else. The
    // manager's own reminder is a separate task on managerMail. A module may list "manager" or "employee" in
    // supportRoles - they are audience roles resolved from the PI record with no team and no module contacts
    // behind them, so they are skipped here rather than resolved to a mailbox.
    @Override
    public String approverMail(RetireItem item, RetireWorkflowDef def) {
        RetireModule module = def.getModule();
        if (module == null) {
            logger.warn("Workflow def {} has no module, so no support team can be addressed for the approver reminder.",
                    def.getId());
            return "";
        }
        RegionGroup group = def.getWorkflow().getGroup();
        Set<String> mails = new LinkedHashSet<>();
        // Iterating teams rather than the supportRoles entries keeps the pseudo-roles out by construction:
        // only a team that actually exists in LA_RETIRE_TEAM can be addressed.
        for (RetireTeam team : retireTeamRepository.findByGroup(group)) {
            String baseName = RoleUtil.baseName(team.getTeamName(), group);
            if (ROLE_EMPLOYEE.equalsIgnoreCase(baseName) || ROLE_MANAGER.equalsIgnoreCase(baseName)) {
                continue;
            }
            if (RoleUtil.supportsRole(module.getSupportRoles(), group, baseName)) {
                addMails(mails, teamRecipients(team, module, item.getSource()));
            }
        }
        if (mails.isEmpty()) {
            logger.warn("No support team mailbox resolved for module {} of workflow def {}, "
                    + "the approver reminder will be skipped.", module.getProcessId(), def.getId());
        }
        return String.join(",", mails);
    }

    private void addMail(Set<String> recipients, String mail) {
        if (StringUtils.isNotBlank(mail)) {
            recipients.add(mail.trim());
        }
    }

    private List<String> splitCsv(String csv) {
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotEmpty)
                .toList();
    }
}
