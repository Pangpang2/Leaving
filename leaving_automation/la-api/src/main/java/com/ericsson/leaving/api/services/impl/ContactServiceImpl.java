package com.ericsson.leaving.api.services.impl;

import com.ericsson.leaving.api.models.jpa.*;
import com.ericsson.leaving.api.services.ContactService;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.repo.*;
import com.ericsson.leaving.api.services.utils.RoleUtil;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class ContactServiceImpl implements ContactService {

    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final ModuleRepository moduleRepository;
    private final ModuleContactRepository contactRepository;
    private final AuthEntityRepository authEntityRepository;
    private final RegionGroupService groupService;

    public ContactServiceImpl(TeamRepository teamRepository, UserRepository userRepository,
                              ModuleRepository moduleRepository,
                              ModuleContactRepository contactRepository,
                              AuthEntityRepository authEntityRepository,
                              RegionGroupService groupService) {
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
        this.moduleRepository = moduleRepository;
        this.contactRepository = contactRepository;
        this.authEntityRepository = authEntityRepository;
        this.groupService = groupService;
    }

    @Override
    public List<TeamInfo> getAllTeams() {
        return teamRepository.findAll();
    }

    @Override
    public Optional<TeamInfo> getTeamById(Integer id) {
        return teamRepository.findById(id);
    }

    @Override
    public Optional<TeamInfo> getTeamByName(String name) {
        return teamRepository.findByTeamName(name);
    }

    @Override
    public List<TeamInfo> getTeamsByBaseName(String baseName) {
        return teamRepository.findAll().stream()
            .filter(t -> RoleUtil.baseName(t.getTeamName(), t.getGroup()).equalsIgnoreCase(baseName))
            .toList();
    }

    @Override
    public List<ModuleInfo> getTeamModules(TeamInfo team) {
        List<ModuleInfo> moduleList = moduleRepository.findAll();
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
    public List<ModuleContact> getModuleContacts(RequestInfo request, ModuleInfo module, Integer teamId) {
        List<ModuleContact> contactList = module.getContacts().stream()
                .filter(mc -> Objects.equals(mc.getUser().getTeam().getId(), teamId))
                .filter(mc -> mc.getUser().getActive())
                .toList();
        if (request != null) {
            Integer legalEntityId = request.getWorkflow().getLegalEntity().getId();
            String city = request.getEmployee().getCity();
            contactList = contactList.stream()
                    .filter(mc -> Objects.equals(mc.getAuthEntity().getLegalEntity().getId(), legalEntityId))
                    .filter(mc -> mc.getAuthEntity().getCity().getContent().equalsIgnoreCase(city))
                    .toList();
        }
        return contactList;
    }

    @Override
    public List<ModuleContact> getModuleContacts(String moduleProcessId, String cropId, Integer teamId) {
        Optional<TeamInfo> team = teamRepository.findById(teamId);
        if (team.isEmpty()) {
            throw new RuntimeException("Cannot find team with id " + teamId);
        }
        Optional<ModuleInfo> module = moduleRepository.findByProcessIdAndGroup(
            moduleProcessId, team.get().getGroup());
        return module.map(
                m -> m.getContacts().stream()
                        .filter(mc -> mc.getUser().getEmployee().getCropId().equalsIgnoreCase(cropId) &&
                                Objects.equals(mc.getUser().getTeam().getId(), teamId))
                        .toList()
        ).orElse(Collections.emptyList());
    }

    @Override
    public List<AuthEntity> getTeamAuthEntities(Integer teamId) {
        Optional<TeamInfo> team = teamRepository.findById(teamId);
        if (team.isEmpty()) {
            throw new RuntimeException("Cannot find team with id " + teamId);
        }
        return authEntityRepository.findByRegionGroup(team.get().getGroup());
    }

    @Override
    public void updateTeamSetting(TeamInfo team) {
        teamRepository.saveAndFlush(team);
    }

    @Override
    public void updateModuleOverdue(Integer moduleId, String overdue) {
        Optional<ModuleInfo> module = moduleRepository.findById(moduleId);
        module.ifPresent(m -> {
            m.setRemindTime(overdue);
            moduleRepository.saveAndFlush(m);
        });
    }

    @Override
    public void updateModuleContact(TeamUser user, String moduleProcessId, List<Integer> authIdList) {
        Optional<ModuleInfo> module = moduleRepository.findByProcessIdAndGroup(moduleProcessId, user.getTeam().getGroup());
        if (module.isPresent()) {
            List<ModuleContact> contacts = module.get().getContacts().stream()
                    .filter(mc -> mc.getUser().getEmployee().getCropId().equalsIgnoreCase(user.getEmployee().getCropId()))
                    .toList();
            // remove the ones that no longer needed
            List<ModuleContact> toDelete = contacts.stream().filter(mc ->
                    !authIdList.contains(mc.getAuthEntity().getId())
            ).toList();
            contactRepository.deleteAllInBatch(toDelete);
            // add the ones that are newly added
            List<ModuleContact> toAdd = new ArrayList<>();
            List<Integer> missing = authIdList.stream()
                    .filter(authId -> contacts.stream().noneMatch(mc -> Objects.equals(mc.getAuthEntity().getId(), authId)))
                    .toList();
            for (Integer authId : missing) {
                ModuleContact mc = new ModuleContact();
                mc.setEmployeeId(user.getEmployee().getId());
                mc.setUser(user);
                mc.setModule(module.get());
                mc.setAuthEntity(authEntityRepository.findById(authId).orElse(null));
                toAdd.add(mc);
            }
            contactRepository.saveAll(toAdd);
            contactRepository.flush();
        }
    }

    @Override
    public Optional<TeamUser> getTeamUser(String memberCropId, Integer teamId) {
        return userRepository.findByCropIdAndTeam(memberCropId, teamId);
    }
}
