package com.ericsson.leaving.api.services;

import com.ericsson.leaving.api.models.jpa.ContentShort;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.ModuleInfo;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.RequestInfo;
import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ContentService {
    String getReminder(String key, RegionGroup group);
    void updateReminder(String key, RegionGroup group, String reminder);
    String getPrivacyPolicy(RegionGroup group);
    void updatePrivacyPolicy(String privacy, RegionGroup group);
    String getResignationLetter(RequestInfo request, Boolean sign);
    String getServiceInvention(Boolean sign, RegionGroup group);
    String getDelegateReminder(RegionGroup group);
    String getCwtTemplate(EmployeePI employee);
    String getRejectNotify(ModuleInfo module);
    List<ContentShort> getMetadataList(Integer type, RegionGroup group);
    Optional<ContentShort> getMetadataByContent(Integer type, String content, RegionGroup group);
    Map<String, Boolean> getMetadataAuthMap(ContentShort entity, RegionGroup group);
    void addMetadata(Integer type, String content, RegionGroup group, Map<String, Boolean> authEntities);
    void updateMetadata(Integer entityId, String content, Map<String, Boolean> authEntities);
    void updateBulk(Boolean available, List<Integer> idList);
    String getRemindNoticeTemplate(RegionGroup group);
    String getRemindNotice(RequestInfo request);
    void updateRemindNotice(String content, RegionGroup group);
    String getNoticeMail(RequestInfo request, String template);
    String getErrorTemplate(String request, String error);
    String getTaskNoticeTemplate(RequestInfo request, ModuleInfo module);
    String getEmployeePostNotice(RegionGroup group);
    String getManagerPostNotice(EmployeePI employee);
    String getWecomNotice(EmployeePI employee);
    String getCancellationTemplate(RequestInfo request);
    String getDelegationTemplate(RequestInfo request);
    String getMvmFailureNotice(String cropId, String request, String message);
    void updateLastNoticeCheck(Timestamp timestamp);
    Timestamp getLastNoticeCheck();
    String getFescoNoticeAfterItApprove(EmployeePI employee);
    String getRetirementNotice(String contentKey, RetireItem item, RegionGroup group);
}
