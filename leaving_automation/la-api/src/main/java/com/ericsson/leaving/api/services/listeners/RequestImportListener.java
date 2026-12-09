package com.ericsson.leaving.api.services.listeners;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.springframework.validation.Validator;

import com.ericsson.leaving.api.models.RequestCreateBean;
import com.ericsson.leaving.api.models.RequestImportRow;
import com.ericsson.leaving.api.models.RowError;
import com.ericsson.leaving.api.models.jpa.ContentShort;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.Workflow;
import com.ericsson.leaving.api.services.ContentService;
import com.ericsson.leaving.api.services.MemberService;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.repo.WorkflowRepository;

// Validates each Excel row against the same checks RequestServiceImpl.createRequest performs,
// so that a fully validated bean can be replayed through createRequest without runtime failures.
public class RequestImportListener extends BaseImportListener<RequestImportRow> {
    // attribute keys of the map returned by MemberService.getEmployeeEgad, which keeps the legacy EGAD names.
    // Only the region and the line manager are still read from the profile, every other column is typed in.
    private static final String ATTR_REGION = "co";
    private static final String ATTR_LINE_MANAGER = "manager";

    private final List<RequestCreateBean> data = new ArrayList<>();
    private final Set<String> seenCropIds = new HashSet<>();

    private final String operator;
    private final MemberService memberService;
    private final RegionGroupService groupService;
    private final ContentService contentService;
    private final WorkflowRepository workflowRepo;

    public RequestImportListener(Validator validator, String operator, MemberService memberService,
                                 RegionGroupService groupService, ContentService contentService,
                                 WorkflowRepository workflowRepo) {
        super(validator);
        this.operator = operator;
        this.memberService = memberService;
        this.groupService = groupService;
        this.contentService = contentService;
        this.workflowRepo = workflowRepo;
    }

    @Override
    protected void parseDataRow(RequestImportRow excelRow, RowError rowError) {
        if (rowError.hasError()) {
            // bean validation already rejected this row, mandatory fields may be null
            return;
        }

        // check on corp id: uniqueness and existence. The profile is still read from Graph because the region
        // it carries bounds the region group the typed metadata is matched against. Writing an EmployeePI here
        // would poison the shared session for every later row, so the profile is only ever read.
        String cropId = excelRow.getCropId().trim().toUpperCase();
        String legalEntity = excelRow.getLegalEntity().trim();
        Map<String, String> profile = null;

        if (!seenCropIds.add(cropId)) {
            rowError.addValueError("Corp. ID", "Duplicate Corp. ID: " + cropId);
            return;
        }

        try {
            profile = memberService.getEmployeeEgad(cropId);
        } catch (Exception e) {
            logger.warn("Cannot resolve employee {}", cropId, e);
        }
        if (profile == null) {
            rowError.addValueError("Corp. ID", "Unknown or invalid Corp ID: " + cropId);
            return;
        }

        // resolve the home group first: the access check dereferences it and would throw an NPE
        EmployeePI employee = new EmployeePI();
        employee.setCompany(legalEntity);
        employee.setRegion(profile.get(ATTR_REGION));
        RegionGroup homeGroup = groupService.getHomeGroup(employee);
        if (homeGroup == null) {
            rowError.addValueError("Legal Entity", String.format(
                    "Legal entity '%s' is not configured under region '%s'",
                    StringUtils.trim(employee.getCompany()), StringUtils.trim(employee.getRegion())));
            return;
        }
        if (!groupService.hasAccessToGroup(operator, homeGroup)) {
            rowError.addValueError("Corp. ID", "Employee doesn't belong to your region groups: " + cropId);
        }

        // check on manager, existence and non-blank, otherwise createRequest throws a RuntimeException
        // ("Could not find line manager for user") and the whole batch rolls back. Reported under Corp. ID,
        // since the sheet no longer carries a line manager column to point at.
        String profileManager = StringUtils.upperCase(profile.get(ATTR_LINE_MANAGER));
        if (StringUtils.isEmpty(profileManager)) {
            rowError.addValueError("Corp. ID", "Employee has no line manager in profile: " + cropId);
        }

        // last working date must not be in the past, aligned with the web form's min=today constraint
        // (@NotNull above already guarantees a non-null date here)
        if (excelRow.getLastWorkingDate().isBefore(LocalDate.now())) {
            rowError.addValueError("Last Working Date", "Last Working Date cannot be earlier than today: "
                    + excelRow.getLastWorkingDate() + ", employee: " + cropId);
        }

        // city is a home group metadata as well (type=3), but its id is not needed downstream (getChecklist
        // matches on the plain string), so this only rejects a row whose city is unknown or misspelled
        findMetadata(3, excelRow.getCity().trim(), homeGroup, rowError, "City");
        ContentShort legal = findMetadata(0, legalEntity, homeGroup, rowError, "Legal Entity");
        ContentShort contract = findMetadata(1, excelRow.getContractType().trim(), homeGroup, rowError, "Contract Type");
        ContentShort reason = findMetadata(2, excelRow.getLeavingReason().trim(), homeGroup, rowError, "Leaving Reason");

        // check on workflow: only when all three metadata resolved can it be matched
        if (legal != null && contract != null && reason != null) {
            Optional<Workflow> workflow = workflowRepo.findWorkflow(legal.getId(), contract.getId(), reason.getId());
            if (workflow.isEmpty()) {
                rowError.addValueError("Legal Entity + Leaving Reason", String.format(
                        "No workflow defined for legal entity('%s') + contract type('%s') + leaving reason('%s') under region group %s",
                        legal.getContent(), contract.getContent(), reason.getContent(),
                        StringUtils.defaultIfBlank(homeGroup.getGroupName(), "unknown")));
            }
        }

        if (!rowError.hasError()) {
            RequestCreateBean bean = new RequestCreateBean();
            bean.setCropId(cropId);
            bean.setName(excelRow.getName().trim());
            bean.setEmployeeNumber(excelRow.getEmployeeNumber().trim());
            bean.setLineManager(profileManager);
            bean.setLegalEntity(legalEntity);
            bean.setCity(excelRow.getCity().trim());
            bean.setContractType(contract.getContent());
            bean.setLeavingReason(reason.getContent());
            bean.setLeavingReasonSubdivision(StringUtils.trimToNull(excelRow.getLeavingReasonSubdivision()));
            bean.setLastWorkingDate(Date.valueOf(excelRow.getLastWorkingDate()));
            data.add(bean);
        }
    }

    private ContentShort findMetadata(Integer type, String content, RegionGroup group, RowError rowError, String field) {
        if (StringUtils.isBlank(content)) {
            rowError.addValueError(field, "Employee has no " + field + " to match");
            return null;
        }
        Optional<ContentShort> found = contentService.getMetadataByContent(type, content, group);
        if (found.isEmpty()) {
            rowError.addValueError(field, "Unknown or invalid " + field + ": " + content);
            return null;
        }
        return found.get();
    }

    public List<RequestCreateBean> getData() {
        return data;
    }

}
