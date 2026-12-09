package com.ericsson.leaving.api.services;

import java.util.List;
import java.util.Optional;

import com.ericsson.leaving.api.models.jpa.AuthEntity;
import com.ericsson.leaving.api.models.jpa.retirement.RetireModule;
import com.ericsson.leaving.api.models.jpa.retirement.RetireModuleContact;
import com.ericsson.leaving.api.models.jpa.retirement.RetireTeam;
import com.ericsson.leaving.api.models.jpa.retirement.RetireTeamUser;

public interface RetireContactService {
    List<RetireTeam> getAllTeams();
    Optional<RetireTeam> getTeamById(Integer id);
    void updateTeamSetting(RetireTeam team);
    List<RetireModule> getTeamModules(RetireTeam team);
    List<RetireModuleContact> getModuleContacts(String moduleProcessId, String cropId, Integer teamId);
    List<RetireModuleContact> getModuleContacts(RetireModule module);
    List<AuthEntity> getTeamAuthEntities(Integer teamId);
    void updateModuleContact(RetireTeamUser user, String moduleProcessId, List<Integer> authIdList);
    Optional<RetireTeamUser> getTeamUser(String memberCropId, Integer teamId);
}
