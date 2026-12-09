package com.ericsson.leaving.api.services.impl;

import com.ericsson.leaving.api.models.jpa.*;
import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import com.ericsson.leaving.api.services.ContentService;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.repo.AuthEntityRepository;
import com.ericsson.leaving.api.services.repo.ContentLongRepository;
import com.ericsson.leaving.api.services.repo.ContentShortRepository;
import com.ericsson.leaving.api.services.utils.AESUtil;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import java.util.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class ContentServiceImpl implements ContentService {
    private final SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
    private final List<Integer> authEntityType = Arrays.asList(0, 3);

    @Value("${site.url}")
    private String siteUrl;

    private final RegionGroupService groupService;
    private final ContentLongRepository longRepo;
    private final ContentShortRepository shortRepo;
    private final AuthEntityRepository authRepo;
    private final AESUtil aesUtil;

    public ContentServiceImpl(RegionGroupService groupService, ContentLongRepository longRepo, ContentShortRepository shortRepo,
                              AuthEntityRepository authRepo, AESUtil aesUtil) {
        this.groupService = groupService;
        this.longRepo = longRepo;
        this.shortRepo = shortRepo;
        this.authRepo = authRepo;
        this.aesUtil = aesUtil;
    }

    @Override
    public String getReminder(String key, RegionGroup group) {
        Optional<ContentLong> reminder = longRepo.findByContentKeyAndGroup(key, group);
        return reminder.map(ContentLong::getContent).orElse("");
    }

    @Override
    public void updateReminder(String key, RegionGroup group, String reminder) {
        updateContent(key, group, reminder);
    }

    @Override
    public String getPrivacyPolicy(RegionGroup group) {
        Optional<ContentLong> privacy = longRepo.findByContentKeyAndGroup("privacy", group);
        return privacy.map(ContentLong::getContent).orElse("");
    }

    @Override
    public void updatePrivacyPolicy(String privacy, RegionGroup group) {
        updateContent("privacy", group, privacy);
    }

    @Override
    public String getResignationLetter(RequestInfo request, Boolean sign) {
        RegionGroup empGroup = groupService.getHomeGroup(request.getEmployee());
        Optional<ContentLong> letter = longRepo.findByContentKeyAndGroup("letter", empGroup);
        return letter.map(cl -> {
            String content = cl.getContent();
            content = content.replace("cropId", request.getEmployee().getCropId());
            content = content.replace("cropName", request.getEmployee().getCropName());
            content = content.replace("name", (request.getEmployee().getName() == null) ? request.getEmployee().getCropName() : request.getEmployee().getName());
            String idNum = getRawIdNum(request.getEmployee());
            content = content.replace("idNum", sign ? idNum : coverUp(idNum));
            content = content.replace("lastWorkingDate", sdf.format(request.getLastWorkingDate()));
            content = content.replace("noticedDate", sdf.format(request.getNoticeReceivedDate()));
            content = content.replace("signature", sign ? "\r\n\r\n(Signature 签名：______________)" : "");
            return content;
        }).orElse("");
    }

    private String getRawIdNum(EmployeePI employee) {
        String rawIdNum = employee.getIdNum();
        if (rawIdNum != null) {
            try {
                rawIdNum = aesUtil.decode(rawIdNum, employee.getSalt());
            } catch (Exception ignore) {
            }
        } else {
            rawIdNum = "";
        }
        return rawIdNum;
    }

    private String coverUp(String idNum) {
        if (idNum == null) {
            return "";
        }
        int length = idNum.length();
        if (length > 4) {
            StringBuilder builder = new StringBuilder();
            builder.append(idNum, 0, 4);  // use initial 4 chars as plain text
            if (length > 8) {
                builder.append("*".repeat(length - 8));  // cover up for the chars in middle
                builder.append(idNum.substring(length - 4));  // keep last 4 chars as plain text
            } else {
                builder.append("*".repeat(length - 4));  // cover up for the rest chars
            }
            return builder.toString();
        } else {
            return idNum;
        }
    }

    @Override
    public String getServiceInvention(Boolean sign, RegionGroup group) {
        Optional<ContentLong> invention = longRepo.findByContentKeyAndGroup("invention", group);
        String signing = sign ? "<br/><br/><br/>(Signature 签名：______________)" : "";
        return invention.map(cl -> cl.getContent() + signing).orElse("");
    }

    @Override
    public String getDelegateReminder(RegionGroup group) {
        Optional<ContentLong> delegate = longRepo.findByContentKeyAndGroup("delegate", group);
        return delegate.map(ContentLong::getContent).orElse("");
    }

    @Override
    public String getCwtTemplate(EmployeePI employee) {
        RegionGroup empGroup = groupService.getHomeGroup(employee);
        Optional<ContentLong> cwt = longRepo.findByContentKeyAndGroup("cwt", empGroup);
        return cwt.map(cl -> {
            String content = cl.getContent();
            content = content.replace("employeeName", (employee.getName() == null) ? employee.getCropName() : employee.getName());
            content = content.replace("employeeNumber", employee.getEmployeeNumber());
            String idNum = getRawIdNum(employee);
            content = content.replace("idNum", (idNum == null) ? "" : idNum);
            return content;
        }).orElse("");
    }

    @Override
    public String getRejectNotify(ModuleInfo module) {
        Optional<ContentLong> reject = module.getProcessId().equalsIgnoreCase("PendingLeave") ?
                longRepo.findByContentKeyAndGroup("plReject", module.getGroup()) :
                longRepo.findByContentKeyAndGroup("reject", module.getGroup());
        return reject.map(cl -> {
            String content = cl.getContent();
            content = content.replace("siteurl", siteUrl);
            content = content.replace("checkItem", module.getName());
            return content;
        }).orElse("");
    }

    @Override
    public String getRemindNoticeTemplate(RegionGroup group) {
        Optional<ContentLong> remindNotice = longRepo.findByContentKeyAndGroup("overdue", group);
        return remindNotice.map(ContentLong::getContent).orElse("");
    }

    @Override
    public String getRemindNotice(RequestInfo request) {
        RegionGroup empGroup = groupService.getHomeGroup(request.getEmployee());
        Optional<ContentLong> remindNotice = longRepo.findByContentKeyAndGroup("overdue", empGroup);
        return remindNotice.map(cl -> {
            String content = cl.getContent();
            content = content.replace("siteurl", siteUrl);
            if (request != null) {
                Optional<ContentLong> remindTable = longRepo.findByContentKeyAndGroup("overdueTable", empGroup);
                content += remindTable.map(rt -> {
                    String table = rt.getContent();
                    table = table.replace("contractType", request.getWorkflow().getContractType().getContent());
                    table = table.replace("employeeNumber", request.getEmployee().getEmployeeNumber());
                    table = table.replace("employeeName", request.getEmployee().getCropName());
                    table = table.replace("cropId", request.getEmployee().getCropId());
                    table = table.replace("legalEntity", request.getWorkflow().getLegalEntity().getContent());
                    table = table.replace("employeeCity", request.getEmployee().getCity());
                    table = table.replace("lastWorkingDate", sdf.format(request.getLastWorkingDate()));
                    return table;
                }).orElse("");
            }
            return content;
        }).orElse("");
    }

    @Override
    public void updateRemindNotice(String content, RegionGroup group) {
        updateContent("overdue", group, content);
    }

    private void updateContent(String contentKey, RegionGroup group, String newContent) {
        Optional<ContentLong> content = longRepo.findByContentKeyAndGroup(contentKey, group);
        if (content.isPresent()) {
            content.get().setContent(newContent);
            longRepo.saveAndFlush(content.get());
        } else {
            ContentLong newRecord = new ContentLong();
            newRecord.setContentKey(contentKey);
            newRecord.setContent(newContent);
            newRecord.setGroup(group);
            longRepo.saveAndFlush(newRecord);
        }
    }

    @Override
    public List<ContentShort> getMetadataList(Integer type, RegionGroup group) {
        return shortRepo.findByContentTypeAndGroup(type, group);
    }

    @Override
    public Optional<ContentShort> getMetadataByContent(Integer type, String content, RegionGroup group) {
        List<ContentShort> allData = getMetadataList(type, group);
        return allData.stream().filter(cs -> cs.getContent().equalsIgnoreCase(content)).findAny();
    }

    @Override
    public Map<String, Boolean> getMetadataAuthMap(ContentShort entity, RegionGroup group) {
        if (!authEntityType.contains(entity.getContentType())) {
            return null;
        }

        Map<String, Boolean> resultMap = new LinkedHashMap<>();
        if (entity.getContentType() == 0) {
            List<ContentShort> allCities = shortRepo.findByContentTypeAndGroup(3, group);
            List<AuthEntity> existEntities = authRepo.findByLegalEntityId(entity.getId());
            for (ContentShort city : allCities) {
                resultMap.put(city.getContent(),
                        existEntities.stream().anyMatch(ae -> Objects.equals(ae.getCity().getId(), city.getId())));
            }
        } else {
            List<ContentShort> allLegals = shortRepo.findByContentTypeAndGroup(0, group);
            List<AuthEntity> existEntities = authRepo.findByCityId(entity.getId());
            for (ContentShort legal : allLegals) {
                resultMap.put(legal.getContent(),
                        existEntities.stream().anyMatch(ae -> Objects.equals(ae.getLegalEntity().getId(), legal.getId())));
            }
        }
        return resultMap;
    }

    @Override
    public void addMetadata(Integer type, String content, RegionGroup group, Map<String, Boolean> authEntities) {
        ContentShort newRecord = new ContentShort();
        newRecord.setContentType(type);
        newRecord.setContent(content);
        newRecord.setAvailable(true);
        newRecord.setGroup(group);
        newRecord = shortRepo.saveAndFlush(newRecord);

        if (authEntities != null && !authEntities.isEmpty()) {
            mergeAuthEntities(newRecord, authEntities);
        }
    }

    @Override
    public void updateMetadata(Integer entityId, String content, Map<String, Boolean> authEntities) {
        Optional<ContentShort> metadata = shortRepo.findById(entityId);
        if (metadata.isEmpty()) {
            throw new IllegalArgumentException("Unknown entity id: " + entityId);
        }
        metadata.get().setContent(content);
        ContentShort curMeta = shortRepo.saveAndFlush(metadata.get());

        if (authEntities != null && !authEntities.isEmpty()) {
            mergeAuthEntities(curMeta, authEntities);
        }
    }

    private void mergeAuthEntities(ContentShort curMeta, Map<String, Boolean> authEntities) {
        if (!authEntityType.contains(curMeta.getContentType())) {
            // if the current metadata is not LegalEntity (type=0) or City (type=3), return now
            return;
        }

        List<AuthEntity> existEntities;
        if (curMeta.getContentType() == 0) {
            List<ContentShort> allCities = shortRepo.findByContentTypeAndGroup(3, curMeta.getGroup());
            existEntities = authRepo.findByLegalEntityId(curMeta.getId());
            for (Map.Entry<String, Boolean> entry : authEntities.entrySet()) {
                Optional<AuthEntity> found = existEntities.stream()
                        .filter(ae -> ae.getCity().getContent().equalsIgnoreCase(entry.getKey()))
                        .findAny();
                if (found.isPresent() && !entry.getValue()) {
                    // demand entity delete
                    authRepo.delete(found.get());
                } else if (found.isEmpty() && entry.getValue()) {
                    // demand entity insert
                    AuthEntity newEntity = new AuthEntity();
                    newEntity.setLegalEntity(curMeta);
                    Optional<ContentShort> city = allCities.stream()
                            .filter(cs -> cs.getContent().equalsIgnoreCase(entry.getKey()))
                            .findAny();
                    if (city.isEmpty()) {
                        throw new IllegalArgumentException("Unknown city name: " + entry.getKey());
                    }
                    newEntity.setCity(city.get());
                    newEntity.setRegion("China");
                    authRepo.save(newEntity);
                }
            }
        } else {
            List<ContentShort> allLegals = shortRepo.findByContentTypeAndGroup(0, curMeta.getGroup());
            existEntities = authRepo.findByCityId(curMeta.getId());
            for (Map.Entry<String, Boolean> entry : authEntities.entrySet()) {
                Optional<AuthEntity> found = existEntities.stream()
                        .filter(ae -> ae.getLegalEntity().getContent().equalsIgnoreCase(entry.getKey()))
                        .findAny();
                if (found.isPresent() && !entry.getValue()) {
                    // demand entity delete
                    authRepo.delete(found.get());
                } else if (found.isEmpty() && entry.getValue()) {
                    // demand entity insert
                    AuthEntity newEntity = new AuthEntity();
                    Optional<ContentShort> legal = allLegals.stream()
                            .filter(cs -> cs.getContent().equalsIgnoreCase(entry.getKey()))
                            .findAny();
                    if (legal.isEmpty()) {
                        throw new IllegalArgumentException("Unknown legal entity name: " + entry.getKey());
                    }
                    newEntity.setLegalEntity(legal.get());
                    newEntity.setCity(curMeta);
                    newEntity.setRegion("China");
                    authRepo.save(newEntity);
                }
            }
        }
    }

    @Override
    public void updateBulk(Boolean available, List<Integer> idList) {
        List<ContentShort> toUpdate = new ArrayList<>();
        for (Integer id : idList) {
            Optional<ContentShort> target = shortRepo.findById(id);
            if (target.isPresent()) {
                target.get().setAvailable(available);
                toUpdate.add(target.get());
            }
        }
        shortRepo.saveAllAndFlush(toUpdate);
    }

    @Override
    public String getNoticeMail(RequestInfo request, String template) {
        RegionGroup empGroup = groupService.getHomeGroup(request.getEmployee());
        Optional<ContentLong> remindNotice = longRepo.findByContentKeyAndGroup(template, empGroup);
        return remindNotice.map(cl -> {
            String content = cl.getContent();
            content = content.replace("siteurl", siteUrl);
            content = content.replace("contractType", request.getWorkflow().getContractType().getContent());
            content = content.replace("employeeNumber", request.getEmployee().getEmployeeNumber());
            content = content.replace("employeeName", request.getEmployee().getCropName());
            content = content.replace("cropId", request.getEmployee().getCropId());
            content = content.replace("legalEntity", request.getWorkflow().getLegalEntity().getContent());
            content = content.replace("employeeCity", request.getEmployee().getCity());
            content = content.replace("lastWorkingDate", sdf.format(request.getLastWorkingDate()));
            return content;
        }).orElse("");
    }

    @Override
    public String getErrorTemplate(String request, String error) {
        Optional<ContentLong> reject = longRepo.findByContentKeyAndGroup("notifyError", null);
        return reject.map(cl -> {
            String content = cl.getContent();
            content = content.replace("requestDetails", request);
            content = content.replace("errorMessage", error);
            return content;
        }).orElse("");
    }

    @Override
    public String getTaskNoticeTemplate(RequestInfo request, ModuleInfo module) {
        RegionGroup empGroup = groupService.getHomeGroup(request.getEmployee());
        Optional<ContentLong> template = longRepo.findByContentKeyAndGroup("taskNoticeTemplate", empGroup);
        return template.map(cl -> {
            String content = cl.getContent();
            content = content.replace("siteurl", siteUrl);
            content = content.replace("employeeName", request.getEmployee().getCropName());
            content = content.replace("cropId", request.getEmployee().getCropId());
            content = content.replace("checkItem", module.getName());
            return content;
        }).orElse("");
    }

    @Override
    public String getEmployeePostNotice(RegionGroup group) {
        Optional<ContentLong> template = longRepo.findByContentKeyAndGroup("empPostNotice", group);
        return template.map(ContentLong::getContent).orElse("");
    }

    @Override
    public String getManagerPostNotice(EmployeePI employee) {
        RegionGroup empGroup = groupService.getHomeGroup(employee);
        Optional<ContentLong> template = longRepo.findByContentKeyAndGroup("mgrPostNotice", empGroup);
        return template.map(cl -> {
            String content = cl.getContent();
            content = content.replace("employeeName", employee.getCropName());
            content = content.replace("cropId", employee.getCropId());
            return content;
        }).orElse("");
    }

    @Override
    public String getWecomNotice(EmployeePI employee) {
        RegionGroup empGroup = groupService.getHomeGroup(employee);
        Optional<ContentLong> template = longRepo.findByContentKeyAndGroup("wecomRemove", empGroup);
        return template.map(cl -> cl.getContent().replace("employeeName", employee.getCropName())).orElse("");
    }

    @Override
    public String getCancellationTemplate(RequestInfo request) {
        RegionGroup empGroup = groupService.getHomeGroup(request.getEmployee());
        Optional<ContentLong> cancellation = longRepo.findByContentKeyAndGroup("cancellation", empGroup);
        return cancellation.map(cl -> {
            String content = cl.getContent();
            content = content.replace("contractType", request.getWorkflow().getContractType().getContent());
            content = content.replace("employeeNumber", request.getEmployee().getEmployeeNumber());
            content = content.replace("employeeName", request.getEmployee().getCropName());
            content = content.replace("cropId", request.getEmployee().getCropId());
            content = content.replace("legalEntity", request.getWorkflow().getLegalEntity().getContent());
            content = content.replace("employeeCity", request.getEmployee().getCity());
            content = content.replace("lastWorkingDate", sdf.format(request.getLastWorkingDate()));
            return content;
        }).orElse("");
    }

    @Override
    public String getDelegationTemplate(RequestInfo request) {
        RegionGroup empGroup = groupService.getHomeGroup(request.getEmployee());
        Optional<ContentLong> delegation = longRepo.findByContentKeyAndGroup("delegateNotice", empGroup);
        return delegation.map(cl -> {
            String content = cl.getContent();
            content = content.replace("siteurl", siteUrl);
            content = content.replace("contractType", request.getWorkflow().getContractType().getContent());
            content = content.replace("employeeNumber", request.getEmployee().getEmployeeNumber());
            content = content.replace("employeeName", request.getEmployee().getCropName());
            content = content.replace("cropId", request.getEmployee().getCropId());
            content = content.replace("legalEntity", request.getWorkflow().getLegalEntity().getContent());
            content = content.replace("employeeCity", request.getEmployee().getCity());
            content = content.replace("lastWorkingDate", sdf.format(request.getLastWorkingDate()));
            content = content.replace("leavingReason", request.getWorkflow().getLeavingReason().getContent());
            return content;
        }).orElse("");
    }

    @Override
    public String getMvmFailureNotice(String cropId, String request, String message) {
        RegionGroup empGroup = groupService.getHomeGroup(cropId);
        Optional<ContentLong> mvm = longRepo.findByContentKeyAndGroup("mvmFailure", empGroup);
        return mvm.map(cl -> {
            String content = cl.getContent();
            content = content.replace("cropId", cropId);
            content = content.replace("requestType", request);
            content = content.replace("errorMessage", message);
            return content;
        }).orElse("");
    }

    @Override
    public void updateLastNoticeCheck(Timestamp timestamp) {
        Optional<ContentLong> lastNoticeCheck = longRepo.findByContentKeyAndGroup("lastNoticeCheck", null);
        if (lastNoticeCheck.isPresent()) {
            lastNoticeCheck.get().setContent(timestamp.toString());
            longRepo.saveAndFlush(lastNoticeCheck.get());
        } else {
            ContentLong newRecord = new ContentLong();
            newRecord.setContentKey("lastNoticeCheck");
            newRecord.setContent(timestamp.toString());
            newRecord.setGroup(null);
            longRepo.saveAndFlush(newRecord);
        }
    }

    @Override
    public Timestamp getLastNoticeCheck() {
        Optional<ContentLong> lastNoticeCheck = longRepo.findByContentKeyAndGroup("lastNoticeCheck", null);
        return lastNoticeCheck.map(contentLong -> Timestamp.valueOf(contentLong.getContent())).orElse(null);
    }

    @Override
    public String getFescoNoticeAfterItApprove(EmployeePI employee) {
        RegionGroup empGroup = groupService.getHomeGroup(employee);
        Optional<ContentLong> mvm = longRepo.findByContentKeyAndGroup("fescoNotice", empGroup);
        return mvm.map(cl -> {
            String content = cl.getContent();
            content = content.replace("siteurl", siteUrl);
            content = content.replace("cropId", employee.getCropId());
            content = content.replace("cropName", employee.getCropName());
            return content;
        }).orElse("");
    }

    @Override
    public String getRetirementNotice(String contentKey, RetireItem item, RegionGroup group) {
        // Group comes from the retirement workflow, not the employee's home group, so it is passed in.
        Optional<ContentLong> notice = longRepo.findByContentKeyAndGroup(contentKey, group);
        RetireSource source = item.getSource();
        EmployeePI employee = source.getEmployee();
        return notice.map(cl -> {
            String content = cl.getContent();
            content = content.replace("siteurl", siteUrl);
            content = content.replace("employeeName", StringUtils.defaultString(employee.getCropName()));
            content = content.replace("employeeNumber", StringUtils.defaultString(employee.getEmployeeNumber()));
            content = content.replace("cropId", StringUtils.defaultString(employee.getCropId()));
            content = content.replace("contractType", StringUtils.defaultString(source.getContractType()));
            content = content.replace("legalRetireDate", source.getLegalRetireDate().toString());
            content = content.replace("actualRetireDate", (item.getActualRetireDate() == null) ? "-" : item.getActualRetireDate().toString());
            content = content.replace("fescoReviewResult", StringUtils.defaultString(item.getFescoReviewResult(), "-"));
            return content;
        }).orElse("");
    }
}
