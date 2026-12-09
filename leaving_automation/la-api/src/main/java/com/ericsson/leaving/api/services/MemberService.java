package com.ericsson.leaving.api.services;

import com.ericsson.leaving.api.models.UserPI;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.TeamInfo;
import com.ericsson.leaving.api.models.jpa.retirement.RetireTeam;

import org.springframework.security.core.userdetails.UserDetailsService;

import java.util.List;
import java.util.Map;

public interface MemberService extends UserDetailsService {
    void setMemberObjectId(String objectId);
    EmployeePI getEmployeeInfo(String cropId);
    EmployeePI getEmployeeInfo(String cropId, Boolean forceEgad);
    void fetchEmployeesByRole(TeamInfo team);
    void fetchEmployeesForRetirement(RetireTeam team);
    Map<String, String> getEmployeeEgad(String cropId);
    void updateEmployeePI(String cropId, UserPI userInfo) throws Exception;
    void updateLineManager(EmployeePI employee, String lineManager);
    void encryptPersonalInfo();
    EmployeePI updateEmployeePI(EmployeePI employee, String identity) throws Exception;
}
