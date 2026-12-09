package com.ericsson.leaving.api.services.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.ericsson.leaving.api.models.jpa.AuthEntity;
import com.ericsson.leaving.api.models.jpa.retirement.RetireModule;
import com.ericsson.leaving.api.models.jpa.retirement.RetireModuleContact;
import com.ericsson.leaving.api.models.jpa.retirement.RetireTeam;
import com.ericsson.leaving.api.models.jpa.retirement.RetireTeamUser;
import com.ericsson.leaving.api.services.RetireContactService;
import com.ericsson.leaving.api.services.repo.AuthEntityRepository;
import com.ericsson.leaving.api.services.repo.RetireModuleContactRepository;
import com.ericsson.leaving.api.services.repo.RetireModuleRepository;
import com.ericsson.leaving.api.services.repo.RetireTeamRepository;
import com.ericsson.leaving.api.services.repo.RetireUserRepository;
import com.ericsson.leaving.api.services.utils.RoleUtil;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class RetireContactServiceImpl implements RetireContactService {
    private final RetireTeamRepository teamRepo;
    private final RetireUserRepository retireUserRepo;
    private final RetireModuleRepository moduleRepo;
    private final RetireModuleContactRepository contactRepo;
    private final AuthEntityRepository authEntityRepository;

    public RetireContactServiceImpl(RetireTeamRepository teamRepo, RetireUserRepository retireUserRepo,
                                    RetireModuleRepository moduleRepo, RetireModuleContactRepository contactRepo,
                                    AuthEntityRepository authEntityRepository) {
        this.teamRepo = teamRepo;
        this.retireUserRepo = retireUserRepo;
        this.moduleRepo = moduleRepo;
        this.contactRepo = contactRepo;
        this.authEntityRepository = authEntityRepository;
    }

    @Override
    public List<RetireTeam> getAllTeams() {
        return teamRepo.findAll();
    }

    @Override
    public Optional<RetireTeam> getTeamById(Integer id) {
        return teamRepo.findById(id);
    }

    @Override
    public void updateTeamSetting(RetireTeam team) {
        teamRepo.saveAndFlush(team);
    }

    @Override
    public List<RetireModule> getTeamModules(RetireTeam team) {
        List<RetireModule> moduleList = moduleRepo.findAll();
        if (team != null) {
            moduleList = moduleList.stream()
                    .filter(mi -> Objects.equals(mi.getGroup().getId(), team.getGroup().getId()))
                    .filter(mi -> RoleUtil.supportsRole(mi.getSupportRoles(), mi.getGroup(),
                        RoleUtil.baseName(team.getTeamName(), mi.getGroup())))
                    .toList();
        }
        return moduleList;
    }

    @Override
    public List<RetireModuleContact> getModuleContacts(String moduleProcessId, String cropId, Integer teamId) {
        Optional<RetireTeam> team = teamRepo.findById(teamId);
        if (team.isEmpty()) {
            throw new RuntimeException("Cannot find team with id " + teamId);
        }
        Optional<RetireModule> module = moduleRepo.findByProcessIdAndGroup(moduleProcessId, team.get().getGroup());
        return module.map(
                m -> contactRepo.findByModule(m).stream()
                        .filter(mc -> mc.getUser().getEmployee().getCropId().equalsIgnoreCase(cropId) &&
                                Objects.equals(mc.getUser().getTeam().getId(), teamId))
                        .toList()
        ).orElse(Collections.emptyList());
    }

    @Override
    public List<RetireModuleContact> getModuleContacts(RetireModule module) {
        return contactRepo.findByModule(module);
    }

    @Override
    public List<AuthEntity> getTeamAuthEntities(Integer teamId) {
        Optional<RetireTeam> team = teamRepo.findById(teamId);
        if (team.isEmpty()) {
            throw new RuntimeException("Cannot find team with id " + teamId);
        }
        return authEntityRepository.findByRegionGroup(team.get().getGroup());
    }

    @Override
    public void updateModuleContact(RetireTeamUser user, String moduleProcessId, List<Integer> authIdList) {
        Optional<RetireModule> module = moduleRepo.findByProcessIdAndGroup(moduleProcessId, user.getTeam().getGroup());
        if (module.isPresent()) {
            List<RetireModuleContact> contacts = contactRepo.findByModule(module.get()).stream()
                    .filter(mc -> mc.getUser().getEmployee().getCropId().equalsIgnoreCase(user.getEmployee().getCropId()))
                    .toList();
            // remove the ones that no longer needed
            List<RetireModuleContact> toDelete = contacts.stream().filter(mc ->
                    !authIdList.contains(mc.getAuthEntity().getId())
            ).toList();
            contactRepo.deleteAllInBatch(toDelete);
            // add the ones that are newly added
            List<RetireModuleContact> toAdd = new ArrayList<>();
            List<Integer> missing = authIdList.stream()
                    .filter(authId -> contacts.stream().noneMatch(mc -> Objects.equals(mc.getAuthEntity().getId(), authId)))
                    .toList();
            for (Integer authId : missing) {
                RetireModuleContact mc = new RetireModuleContact();
                mc.setUser(user);
                mc.setModule(module.get());
                mc.setAuthEntity(authEntityRepository.findById(authId).orElse(null));
                toAdd.add(mc);
            }
            contactRepo.saveAll(toAdd);
            contactRepo.flush();
        }
    }

    @Override
    public Optional<RetireTeamUser> getTeamUser(String memberCropId, Integer teamId) {
        return retireUserRepo.findByCropIdAndTeam(memberCropId, teamId);
    }
}
