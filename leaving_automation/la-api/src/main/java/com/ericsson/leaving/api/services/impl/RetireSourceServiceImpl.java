package com.ericsson.leaving.api.services.impl;

import java.io.IOException;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.fesod.sheet.FesodSheet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.Validator;
import org.springframework.web.multipart.MultipartFile;

import com.ericsson.leaving.api.models.ImportResultResponse;
import com.ericsson.leaving.api.models.enums.RetireSourceStateEnum;
import com.ericsson.leaving.api.models.jpa.ContentShort;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import com.ericsson.leaving.api.models.jpa.retirement.RetireWorkflow;
import com.ericsson.leaving.api.models.retire.RetireItemBrief;
import com.ericsson.leaving.api.models.retire.RetireSourceCreateBean;
import com.ericsson.leaving.api.models.retire.RetireSourceDetails;
import com.ericsson.leaving.api.models.retire.RetireSourceImportRequest;
import com.ericsson.leaving.api.models.retire.RetireSourceUpdateBean;
import com.ericsson.leaving.api.services.MemberService;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.RetireSourceService;
import com.ericsson.leaving.api.services.RetirementTriggerService;
import com.ericsson.leaving.api.services.listeners.RetireSourceImportListener;
import com.ericsson.leaving.api.services.repo.ContentShortRepository;
import com.ericsson.leaving.api.services.repo.RetireItemRepository;
import com.ericsson.leaving.api.services.repo.RetireSourceRepository;
import com.ericsson.leaving.api.services.repo.RetireWorkflowRepository;
import com.ericsson.leaving.api.services.utils.GraphUtil;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class RetireSourceServiceImpl implements RetireSourceService {
    private final Logger logger = LoggerFactory.getLogger(RetireSourceServiceImpl.class);

    // Same business zone as RetirementTriggerServiceImpl, so remaining days match the trigger's lead-day window
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");

    private final RetireSourceRepository sourceRepo;
    private final RetireItemRepository itemRepo;
    private final RetireWorkflowRepository workflowRepo;
    private final ContentShortRepository shortRepo;

    private final MemberService memberService;
    private final RegionGroupService groupService;
    private final RetirementTriggerService triggerService;
    private final GraphUtil graphUtil;
    private final Validator validator;

    public RetireSourceServiceImpl(RetireSourceRepository sourceRepo, ContentShortRepository shortRepo,
                                   RetireItemRepository itemRepo, RetireWorkflowRepository workflowRepo,
                                   MemberService memberService, RegionGroupService groupService,
                                   RetirementTriggerService triggerService, GraphUtil groupUtil, Validator validator) {
        this.sourceRepo = sourceRepo;
        this.itemRepo = itemRepo;
        this.workflowRepo = workflowRepo;
        this.shortRepo = shortRepo;

        this.memberService = memberService;
        this.groupService = groupService;
        this.triggerService = triggerService;
        this.graphUtil = groupUtil;
        this.validator = validator;
    }

    @Override
    public List<RetireSource> getSources(List<RegionGroup> groups, Boolean activeOnly, String cropIds,
                                         LocalDate legalRetireDateFrom, LocalDate legalRetireDateTo) {
        List<RetireSource> groupSources = sourceRepo.findByWorkflowGroupIn(groups);
        if (activeOnly) {
            groupSources.removeIf(src -> src.getSourceState() == RetireSourceStateEnum.CANCELLED);
        }
        if (StringUtils.isNotBlank(cropIds)) {
            Set<String> ids = Arrays.stream(cropIds.split(","))
                .map(id -> id.trim().toUpperCase())
                .filter(StringUtils::isNotEmpty)
                .collect(Collectors.toSet());
            if (!ids.isEmpty()) {
                groupSources.removeIf(src -> src.getEmployee() == null || !ids.contains(src.getEmployee().getCropId()));
            }
        }
        if (legalRetireDateFrom != null) {
            groupSources.removeIf(src -> src.getLegalRetireDate() == null
                || src.getLegalRetireDate().toLocalDate().isBefore(legalRetireDateFrom));
        }
        if (legalRetireDateTo != null) {
            groupSources.removeIf(src -> src.getLegalRetireDate() == null
                || src.getLegalRetireDate().toLocalDate().isAfter(legalRetireDateTo));
        }
        // sort by legal retire date asc
        groupSources.sort(Comparator.comparing(RetireSource::getLegalRetireDate));
        return groupSources;
    }

    @Override
    public RetireSource getSource(List<RegionGroup> groups, Integer id) {
        RetireSource record = sourceRepo.findById(id)
            .orElseThrow(() -> new RuntimeException("Cannot find retirement source: " + id));
        if (!containsGroup(groups, record.getWorkflow().getGroup())) {
            logger.error("Retirement source {} does not belong to the granted region groups", id);
            throw new RuntimeException("Cannot access retirement source from another region group");
        }
        return record;
    }

    @Override
    public RetireSourceDetails getSourceDetails(List<RegionGroup> groups, Integer id) {
        RetireSource record = getSource(groups, id);
        RetireSourceDetails details = new RetireSourceDetails();
        details.setSource(record);
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        List<RetireItemBrief> items = new ArrayList<>();
        for (RetireItem item : itemRepo.findBySourceOrderByCreateTimeAsc(record)) {
            items.add(item.toItemBrief(today));
        }
        details.setItems(items);
        return details;
    }

    @Override
    public String createSource(String operator, List<RegionGroup> groups, RetireSourceCreateBean bean) {
        EmployeePI employee = memberService.getEmployeeInfo(bean.getCropId().toUpperCase());
        RegionGroup homeGroup = groupService.getHomeGroup(employee);
        if (!containsGroup(groups, homeGroup)) {
            throw new RuntimeException("Employee doesn't belong to your region groups: " + bean.getCropId());
        }
        List<RetireWorkflow> workflows = workflowRepo.findByGroup(homeGroup);
        if (workflows.isEmpty()) {
            logger.error("Cannot find retirement workflow for region group: {}", homeGroup.getGroupName());
            throw new RuntimeException("Cannot find retirement workflow");
        }

        Timestamp now = Timestamp.valueOf(LocalDateTime.now());

        RetireSource record = new RetireSource();
        record.setEmployee(employee);
        record.setWorkflow(workflows.get(0));
        record.setDateOfBirth(bean.getDateOfBirth());
        record.setContractType(bean.getContractType());
        record.setLegalRetireDate(bean.getLegalRetireDate());
        if (bean.getLatestRetireDate() == null) {
            // if latestRetireDate is not provided, default it to 1-year after legalRetireDate
            LocalDate legalDate = bean.getLegalRetireDate().toLocalDate();
            LocalDate targetLatest = legalDate.plusYears(1L);
            record.setLatestRetireDate(Date.valueOf(targetLatest));
        } else {
            record.setLatestRetireDate(bean.getLatestRetireDate());
        }
        record.setSourceState(RetireSourceStateEnum.QUEUED);
        record.setCreateTime(now);
        record.setCreatedBy(operator);
        record.setLastModifiedTime(now);
        record.setLastModifiedBy(operator);
        sourceRepo.saveAndFlush(record);

        logger.info("[{}] retirement source created successfully.", operator);
        return bean.getCropId();
    }

    @Override
    public String updateSource(String operator, List<RegionGroup> groups, Integer id, RetireSourceUpdateBean bean) {
        RetireSource record = getSource(groups, id);
        if (record.getSourceState() != RetireSourceStateEnum.QUEUED) {
            throw new RuntimeException("Only queued retirement source can be updated");
        }

        try {
            alignEmployeeInfo(record.getEmployee(), bean.getEmployeeNumber(), bean.getEmployeeName(),
                bean.getLegalEntity(), bean.getLocation(), bean.getGender(), null);
        } catch (Exception e) {
            logger.error("Failed to update employee info.", e);
            throw new RuntimeException("Failed to update employee info", e);
        }

        record.setDateOfBirth(bean.getDateOfBirth());
        record.setContractType(bean.getContractType());
        record.setLegalRetireDate(bean.getLegalRetireDate());
        if (bean.getLatestRetireDate() == null) {
            // if latestRetireDate is not provided, default it to 1-year after legalRetireDate
            LocalDate targetLatest = bean.getLegalRetireDate().toLocalDate().plusYears(1L);
            record.setLatestRetireDate(Date.valueOf(targetLatest));
        } else {
            record.setLatestRetireDate(bean.getLatestRetireDate());
        }
        record.setLastModifiedTime(Timestamp.valueOf(LocalDateTime.now()));
        record.setLastModifiedBy(operator);
        sourceRepo.saveAndFlush(record);

        logger.info("[{}] retirement source {} updated.", operator, id);
        return record.getEmployee().getCropId();
    }

    @Override
    public boolean scanSource(String operator, List<RegionGroup> groups, Integer id) {
        RetireSource record = getSource(groups, id);
        if (record.getSourceState() != RetireSourceStateEnum.QUEUED) {
            throw new RuntimeException("Only queued retirement source can be scanned");
        }
        boolean triggered = triggerService.triggerSource(record);
        logger.info("[{}] retirement source {} scanned, triggered={}.", operator, id, triggered);
        return triggered;
    }

    @Override
    public ImportResultResponse<String> importSources(String operator, List<RegionGroup> groups, MultipartFile file)
            throws IOException {
        logger.info("[{}] Importing retirement sources from file {}", operator, file.getOriginalFilename());
        validateExcelFile(file);

        List<ContentShort> legalEntities = new ArrayList<>();
        List<ContentShort> contractTypes = new ArrayList<>();
        List<ContentShort> cites = new ArrayList<>();
        for (RegionGroup group : groups) {
            legalEntities.addAll(shortRepo.findByContentTypeAndGroup(0, group));
            contractTypes.addAll(shortRepo.findByContentTypeAndGroup(1, group));
            cites.addAll(shortRepo.findByContentTypeAndGroup(3, group));
        }
        RetireSourceImportListener listener = new RetireSourceImportListener(
            validator, graphUtil, groupService, groups,
            legalEntities, contractTypes, cites);
        FesodSheet.read(file.getInputStream(), RetireSourceImportRequest.class, listener)
            .sheet()
            .headRowNumber(1)
            .doRead();

        ImportResultResponse<String> result = new ImportResultResponse<>();
        if (listener.hasError()) {
            result.setErrors(listener.getErrors());
            return result;
        }

        List<RetireSourceImportRequest> requests = listener.getData();
        if (requests.isEmpty()) {
            throw new RuntimeException("Excel file is empty");
        }

        Map<Integer, RetireWorkflow> workflowCache = new HashMap<>();
        List<RetireSource> toInsert = new ArrayList<>();
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        for (RetireSourceImportRequest req : requests) {
            EmployeePI employee = memberService.getEmployeeInfo(req.getCropId());
            try {
                employee = alignEmployeeInfo(employee, req);
            } catch (Exception e) {
                logger.error("Failed to update employee info.", e);
            }
            RegionGroup homeGroup = groupService.getHomeGroup(employee);
            RetireWorkflow workflow = workflowCache.computeIfAbsent(homeGroup.getId(), gid -> {
                List<RetireWorkflow> workflows = workflowRepo.findByGroup(homeGroup);
                if (workflows.isEmpty()) {
                    logger.error("Cannot find retirement workflow for region group: {}", homeGroup.getGroupName());
                    throw new RuntimeException("Cannot find retirement workflow");
                }
                return workflows.get(0);
            });
            RetireSource record = new RetireSource();
            record.setEmployee(employee);
            record.setWorkflow(workflow);
            record.setDateOfBirth(Date.valueOf(req.getDateOfBirth()));
            record.setContractType(req.getContractType());
            record.setLegalRetireDate(Date.valueOf(req.getLegalRetireDate()));
            record.setLatestRetireDate(Date.valueOf(req.getLatestRetireDate()));
            record.setSourceState(RetireSourceStateEnum.QUEUED);
            record.setCreateTime(now);
            record.setCreatedBy(operator);
            record.setLastModifiedTime(now);
            record.setLastModifiedBy(operator);
            toInsert.add(record);
        }

        sourceRepo.saveAllAndFlush(toInsert);
        logger.info("[{}] {} retirement source(s) imported successfully.", operator, toInsert.size());
        result.setImportResults(toInsert.stream().map(RetireSource::getEmployee).map(EmployeePI::getCropId).toList());
        return result;
    }

    @Override
    public String cancelSource(String operator, List<RegionGroup> groups, Integer id, String reason) {
        RetireSource record = getSource(groups, id);
        if (record.getSourceState() != RetireSourceStateEnum.QUEUED) {
            throw new RuntimeException("Only queued retirement source can be cancelled");
        }

        record.setSourceState(RetireSourceStateEnum.CANCELLED);
        record.setVoidReason(reason);
        record.setLastModifiedTime(Timestamp.valueOf(LocalDateTime.now()));
        record.setLastModifiedBy(operator);
        sourceRepo.saveAndFlush(record);

        logger.info("[{}] retirement source {} cancelled.", operator, id);
        return record.getEmployee().getCropId();
    }

    private EmployeePI alignEmployeeInfo(EmployeePI employee, RetireSourceImportRequest request) throws Exception {
        return alignEmployeeInfo(employee, request.getEmployeeNumber(), request.getEmployeeName(),
            request.getLegalEntity(), request.getLocation(), request.getGender(), request.getIdentity());
    }

    private EmployeePI alignEmployeeInfo(EmployeePI employee, String employeeNumber, String employeeName,
                                         String legalEntity, String location, String gender, String identity)
            throws Exception {
        boolean changed = false;
        if (StringUtils.isNotBlank(employeeNumber) && !employeeNumber.equals(employee.getEmployeeNumber())) {
            employee.setEmployeeNumber(employeeNumber);
            changed = true;
        }
        if (StringUtils.isNotBlank(employeeName) && !employeeName.equals(employee.getCropName())) {
            employee.setCropName(employeeName);
            changed = true;
        }
        if (StringUtils.isNotBlank(legalEntity) && !legalEntity.equals(employee.getCompany())) {
            employee.setCompany(legalEntity);
            changed = true;
        }
        if (StringUtils.isNotBlank(location) && !location.equals(employee.getCity())) {
            employee.setCity(location);
            changed = true;
        }
        if (StringUtils.isNotBlank(gender) && !gender.equals(employee.getGender())) {
            employee.setGender(gender);
            changed = true;
        }
        return (changed) ? memberService.updateEmployeePI(employee, identity) : employee;
    }

    private boolean containsGroup(List<RegionGroup> groups, RegionGroup group) {
        return group != null && groups.stream().anyMatch(g -> Objects.equals(g.getId(), group.getId()));
    }

    private void validateExcelFile(MultipartFile file) {
        String extension = FilenameUtils.getExtension(file.getOriginalFilename());
        if (!StringUtils.equalsAnyIgnoreCase(extension, "xlsx", "xls")) {
            throw new RuntimeException("Only Excel files (.xlsx, .xls) are supported");
        }
    }

}
