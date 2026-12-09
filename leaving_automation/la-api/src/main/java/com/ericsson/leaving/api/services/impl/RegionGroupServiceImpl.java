package com.ericsson.leaving.api.services.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.ericsson.leaving.api.config.BotAccounts;
import com.ericsson.leaving.api.models.jpa.ContentShort;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.TeamInfo;
import com.ericsson.leaving.api.models.jpa.TeamUser;
import com.ericsson.leaving.api.models.jpa.retirement.RetireTeam;
import com.ericsson.leaving.api.models.jpa.retirement.RetireTeamUser;
import com.ericsson.leaving.api.services.MemberService;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.repo.ContentShortRepository;
import com.ericsson.leaving.api.services.utils.RoleUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class RegionGroupServiceImpl implements RegionGroupService {

    private final MemberService memberService;
    private final ContentShortRepository shortRepo;

    public RegionGroupServiceImpl(MemberService memberService, ContentShortRepository shortRepo) {
        this.memberService = memberService;
        this.shortRepo = shortRepo;
    }

    @Override
    public RegionGroup getHomeGroup(String cropId) {
        EmployeePI employee = memberService.getEmployeeInfo(cropId);
        return getHomeGroup(employee);
    }

    @Override
    public RegionGroup getHomeGroup(EmployeePI employee) {
        Optional<ContentShort> legalEntity = shortRepo.findByLegalEntityAndGroupRegion(
            employee.getCompany().toUpperCase(), employee.getRegion().toLowerCase());
        return legalEntity.map(ContentShort::getGroup).orElse(null);
    }

    @Override
    public RegionGroup getRegionGroup(String cropId, String role) {
        if (role == null || role.isBlank()) {
            return getHomeGroup(cropId);
        }

        EmployeePI curUser = memberService.getEmployeeInfo(cropId);
        String roleName = role.toLowerCase();
        if (roleName.startsWith("retire_")) {
            String target = roleName.substring(7);
            return curUser.getRetireUsers().stream()
                .map(RetireTeamUser::getTeam)
                .filter(team -> teamMatchesRole(team.getTeamName(), team.getGroup(), target))
                .map(RetireTeam::getGroup)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
        } else {
            return curUser.getUsers().stream()
                .map(TeamUser::getTeam)
                .filter(team -> teamMatchesRole(team.getTeamName(), team.getGroup(), roleName))
                .map(TeamInfo::getGroup)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
        }
    }

    @Override
    public List<RegionGroup> getRegionGroups(String cropId, String role) {
        if (role == null || role.isBlank()) {
            RegionGroup home = getHomeGroup(cropId);
            return home == null ? new ArrayList<>() : List.of(home);
        }

        EmployeePI curUser = memberService.getEmployeeInfo(cropId);
        String roleName = role.toLowerCase();
        boolean retire = roleName.startsWith("retire_");
        if (retire) {
            roleName = roleName.substring(7);
        }
        Map<Integer, RegionGroup> groups = new LinkedHashMap<>();
        if (retire) {
            for (RetireTeamUser tu : curUser.getRetireUsers()) {
                RetireTeam team = tu.getTeam();
                if (team.getGroup() != null && teamMatchesRole(team.getTeamName(), team.getGroup(), roleName)) {
                    groups.putIfAbsent(team.getGroup().getId(), team.getGroup());
                }
            }
        } else {
            for (TeamUser tu : curUser.getUsers()) {
                TeamInfo team = tu.getTeam();
                if (team.getGroup() != null && teamMatchesRole(team.getTeamName(), team.getGroup(), roleName)) {
                    groups.putIfAbsent(team.getGroup().getId(), team.getGroup());
                }
            }
        }
        return new ArrayList<>(groups.values());
    }

    private boolean teamMatchesRole(String teamName, RegionGroup group, String roleName) {
        if (RoleUtil.isAdminFamily(roleName)) {
            return RoleUtil.isAdminFamily(teamName)
                && RoleUtil.adminRoleName(group).equalsIgnoreCase(roleName);
        }
        return RoleUtil.baseName(teamName, group).equalsIgnoreCase(roleName);
    }

    @Override
    public boolean hasAccessToGroup(String cropId, RegionGroup targetGroup) {
        EmployeePI curUser = memberService.getEmployeeInfo(cropId);
        return curUser.getUsers().stream()
            .map(TeamUser::getTeam)
            .map(TeamInfo::getGroup)
            .anyMatch(group -> Objects.equals(group.getId(), targetGroup.getId()));
    }

    @Override
    public boolean hasAccessToEmployee(String cropId, EmployeePI employee) {
        if (BotAccounts.isBot(cropId)) {
            // NoticeBot has access to all groups
            return true;
        }

        RegionGroup empGroup = getHomeGroup(employee);
        return hasAccessToGroup(cropId, empGroup);
    }

    @Override
    public boolean hasAccessToLegalEntity(String cropId, ContentShort legalEntity) {
        return hasAccessToGroup(cropId, legalEntity.getGroup());
    }

    @Override
    public boolean hasRetireAccessToGroup(String cropId, RegionGroup targetGroup) {
        EmployeePI curUser = memberService.getEmployeeInfo(cropId);
        return curUser.getRetireUsers().stream()
            .map(RetireTeamUser::getTeam)
            .map(RetireTeam::getGroup)
            .anyMatch(group -> Objects.equals(group.getId(), targetGroup.getId()));
    }

    @Override
    public boolean hasRetireAccessToEmployee(String cropId, EmployeePI employee) {
        if (BotAccounts.isBot(cropId)) {
            // NoticeBot has access to all groups
            return true;
        }

        RegionGroup empGroup = getHomeGroup(employee);
        return hasRetireAccessToGroup(cropId, empGroup);
    }
}
