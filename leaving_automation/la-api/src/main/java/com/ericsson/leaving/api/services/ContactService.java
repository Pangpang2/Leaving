package com.ericsson.leaving.api.services;

import com.ericsson.leaving.api.models.jpa.*;

import java.util.List;
import java.util.Optional;

public interface ContactService {
    List<TeamInfo> getAllTeams();
    Optional<TeamInfo> getTeamById(Integer id);
    Optional<TeamInfo> getTeamByName(String name);
    List<TeamInfo> getTeamsByBaseName(String baseName);
    void updateTeamSetting(TeamInfo team);
    void updateModuleOverdue(Integer moduleId, String overdue);
    List<ModuleInfo> getTeamModules(TeamInfo team);
    List<ModuleContact> getModuleContacts(RequestInfo request, ModuleInfo module, Integer teamId);
    List<ModuleContact> getModuleContacts(String moduleProcessId, String cropId, Integer teamId);
    List<AuthEntity> getTeamAuthEntities(Integer teamId);
    void updateModuleContact(TeamUser user, String moduleProcessId, List<Integer> authIdList);
    Optional<TeamUser> getTeamUser(String memberCropId, Integer teamId);
}
