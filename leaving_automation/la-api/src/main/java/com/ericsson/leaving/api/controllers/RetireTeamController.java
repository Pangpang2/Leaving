package com.ericsson.leaving.api.controllers;

import com.ericsson.leaving.api.models.*;
import com.ericsson.leaving.api.models.jpa.AuthEntity;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.retirement.*;
import com.ericsson.leaving.api.services.MemberService;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.RetireContactService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/retire/teams")
public class RetireTeamController {
    private final Logger logger = LoggerFactory.getLogger(RetireTeamController.class);

    private final MemberService memberService;
    private final RetireContactService contactService;
    private final RegionGroupService groupService;

    public RetireTeamController(MemberService memberService, RetireContactService contactService,
                                RegionGroupService groupService) {
        this.memberService = memberService;
        this.contactService = contactService;
        this.groupService = groupService;
    }

    @GetMapping
    public ResponseEntity<List<TeamSettings>> getAllTeams(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role) {
        try {
            RegionGroup requestGroup = groupService.getRegionGroup(cropId.toUpperCase(), role);
            if (requestGroup == null) {
                // a role with no retirement team behind it has nothing to display
                return ResponseEntity.ok(Collections.emptyList());
            }

            List<TeamSettings> settings = new ArrayList<>();
            for (RetireTeam team : contactService.getAllTeams()) {
                if (!Objects.equals(requestGroup.getId(), team.getGroup().getId())) {
                    continue;
                }

                TeamSettings ts = new TeamSettings();
                ts.setId(team.getId());
                ts.setName(team.getTeamName());
                ts.setIdmRole(team.getRoleId());
                ts.setContactType(team.getContactType());
                ts.setDefaultMail(team.getTeamMail());
                // get team modules
                fetchTeamModules(team, ts);
                settings.add(ts);
            }
            return ResponseEntity.ok(settings);
        } catch (Exception e) {
            logger.error("Error fetching retirement team list", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Collections.emptyList());
        }
    }

    private void fetchTeamModules(RetireTeam team, TeamSettings settings) {
        List<TeamModule> teamModules = new ArrayList<>();
        if (team.getTeamName().toLowerCase().startsWith("admin")) {
            // no LA_RETIRE_MODULES supportRoles entry matches an admin role, so an admin team
            // would otherwise render an empty right-hand pane
            TeamModule module = new TeamModule();
            module.setProcessId(team.getTeamName());
            module.setModuleName(team.getTeamName());
            // admin members
            fetchTeamMembers(null, team, module);
            teamModules.add(module);
        } else {
            for (RetireModule module : contactService.getTeamModules(team)) {
                TeamModule tm = new TeamModule();
                tm.setProcessId(module.getProcessId());
                // LA_RETIRE_MODULES.name is the tab label
                tm.setModuleName(module.getName());
                // get members
                fetchTeamMembers(module, team, tm);
                teamModules.add(tm);
            }
        }
        settings.setModules(teamModules);
    }

    private void fetchTeamMembers(RetireModule module, RetireTeam team, TeamModule teamModule) {
        List<TeamMember> teamMembers = new ArrayList<>();
        team.getUsers().stream().filter(RetireTeamUser::getActive).map(RetireTeamUser::getEmployee).forEach(member -> {
            TeamMember tm = new TeamMember();
            tm.setCropId(member.getCropId());
            tm.setName(member.getCropName());
            tm.setMail(member.getCropEmail());
            if (module != null) {
                List<RetireModuleContact> contacts = contactService.getModuleContacts(module).stream()
                        .filter(mc -> Objects.equals(mc.getUser().getEmployee().getId(), member.getId()))
                        .toList();
                tm.setAuthList(contacts.stream().map(RetireModuleContact::getAuthEntity).map(AuthEntity::toString).toList());
            }
            teamMembers.add(tm);
        });
        teamModule.setMembers(teamMembers);
    }

    @PostMapping("/{teamId}")
    public ResponseEntity<Boolean> saveTeamSetting(@PathVariable Integer teamId, @RequestBody TeamSettingBean bean) {
        Optional<RetireTeam> team = contactService.getTeamById(teamId);
        if (team.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
        }
        try {
            team.get().setContactType(bean.getContactType());
            team.get().setTeamMail(bean.getDefaultMail());
            contactService.updateTeamSetting(team.get());
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Failed to update settings of retirement team " + team.get().getTeamName(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @PutMapping("/{teamId}/fetch")
    public ResponseEntity<Boolean> fetchEmployeesByRole(@PathVariable Integer teamId) {
        Optional<RetireTeam> team = contactService.getTeamById(teamId);
        if (team.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
        }
        try {
            memberService.fetchEmployeesForRetirement(team.get());
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Failed to fetch employees for retirement team " + team.get().getTeamName(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @GetMapping("/member/{memberCropId}")
    public ResponseEntity<List<MemberEntity>> getMemberContact(
            @PathVariable String memberCropId, @RequestParam Integer team,
            @RequestParam(required = false) String module) {
        try {
            if (module == null) {
                return ResponseEntity.ok(Collections.emptyList());
            }
            List<RetireModuleContact> contacts = contactService.getModuleContacts(module, memberCropId, team);
            List<MemberEntity> results = new ArrayList<>();
            for (AuthEntity authEntity : contactService.getTeamAuthEntities(team)) {
                boolean hasAuth = contacts.stream().anyMatch(mc -> Objects.equals(mc.getAuthEntity().getId(), authEntity.getId()));
                Optional<MemberEntity> entity = results.stream()
                        .filter(me -> Objects.equals(me.getEntityId(), authEntity.getLegalEntity().getId()))
                        .findFirst();
                MemberAuth ma = new MemberAuth();
                ma.setAuthId(authEntity.getId());
                ma.setAuthDesc(authEntity.toString());
                ma.setAuthorized(hasAuth);
                if (entity.isEmpty()) {
                    MemberEntity newEntity = new MemberEntity();
                    newEntity.setEntityId(authEntity.getLegalEntity().getId());
                    newEntity.setEntityName(authEntity.getLegalEntity().getContent());
                    newEntity.getAuthList().add(ma);
                    results.add(newEntity);
                } else {
                    entity.get().getAuthList().add(ma);
                }
            }
            return ResponseEntity.ok(results);
        } catch (Exception e) {
            logger.error("Failed to fetch retirement auth for user " + memberCropId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Collections.emptyList());
        }
    }

    @PostMapping("/member/{memberCropId}")
    public ResponseEntity<Boolean> updateMemberContact(@RequestHeader String cropId, @PathVariable String memberCropId,
                                                       @RequestParam Integer team, @RequestParam String module,
                                                       @RequestBody List<MemberEntity> authConfig) {
        try {
            logger.info("[{}] Updating retirement authorities for {}", cropId, memberCropId);
            List<Integer> authIdList = authConfig.stream()
                    .flatMap(me -> me.getAuthList().stream())
                    .filter(MemberAuth::getAuthorized)
                    .map(MemberAuth::getAuthId)
                    .toList();
            Optional<RetireTeamUser> user = contactService.getTeamUser(memberCropId, team);
            if (user.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
            }
            contactService.updateModuleContact(user.get(), module, authIdList);
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Failed to update retirement authorities for user " + memberCropId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }
}
