package com.ericsson.leaving.api.services;

import com.ericsson.leaving.api.models.jpa.ContentShort;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.RegionGroup;

import java.util.List;

public interface RegionGroupService {
    RegionGroup getHomeGroup(String cropId);
    RegionGroup getHomeGroup(EmployeePI employee);
    RegionGroup getRegionGroup(String cropId, String role);
    List<RegionGroup> getRegionGroups(String cropId, String role);
    boolean hasAccessToGroup(String cropId, RegionGroup targetGroup);
    boolean hasAccessToEmployee(String cropId, EmployeePI employee);
    boolean hasAccessToLegalEntity(String cropId, ContentShort legalEntity);
    boolean hasRetireAccessToGroup(String cropId, RegionGroup targetGroup);
    boolean hasRetireAccessToEmployee(String cropId, EmployeePI employee);
}
