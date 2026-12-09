package com.ericsson.leaving.api.controllers;

import com.ericsson.leaving.api.models.*;
import com.ericsson.leaving.api.models.jpa.*;
import com.ericsson.leaving.api.services.ContactService;
import com.ericsson.leaving.api.services.MemberService;
import com.ericsson.leaving.api.services.RegionGroupService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/teams")
public class TeamController {
    private final Logger logger = LoggerFactory.getLogger(TeamController.class);

    private final MemberService memberService;
    private final ContactService contactService;
    private final RegionGroupService groupService;

    public TeamController(MemberService memberService, ContactService contactService, RegionGroupService groupService) {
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

            List<TeamSettings> settings = new ArrayList<>();
            for (TeamInfo team : contactService.getAllTeams()) {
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
            logger.error("Error fetching team list", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Collections.emptyList());
        }
    }

    private void fetchTeamModules(TeamInfo team, TeamSettings settings) {
        List<TeamModule> teamModules = new ArrayList<>();
        if (team.getTeamName().startsWith("admin")) {
            TeamModule module = new TeamModule();
            module.setProcessId(team.getTeamName());
            module.setModuleName(team.getTeamName());
            // admin members
            fetchTeamMembers(null, team, module);
            teamModules.add(module);
        } else {
            for (ModuleInfo module : contactService.getTeamModules(team)) {
                TeamModule tm = new TeamModule();
                tm.setProcessId(module.getProcessId());
                tm.setModuleName(module.getName());
                // get members
                fetchTeamMembers(module, team, tm);
                teamModules.add(tm);
            }
        }
        settings.setModules(teamModules);
    }

    private void fetchTeamMembers(ModuleInfo module, TeamInfo team, TeamModule teamModule) {
        List<TeamMember> teamMembers = new ArrayList<>();
        team.getUsers().stream().filter(TeamUser::getActive).map(TeamUser::getEmployee).forEach(member -> {
            TeamMember tm = new TeamMember();
            tm.setCropId(member.getCropId());
            tm.setName(member.getCropName());
            tm.setMail(member.getCropEmail());
            if (module != null) {
                List<ModuleContact> contacts = module.getContacts().stream()
                        .filter(mc -> Objects.equals(mc.getUser().getEmployee().getId(), member.getId()))
                        .toList();
                tm.setAuthList(contacts.stream().map(ModuleContact::getAuthEntity).map(AuthEntity::toString).toList());
            }
            teamMembers.add(tm);
        });
        teamModule.setMembers(teamMembers);
    }

    @PostMapping("/{teamId}")
    public ResponseEntity<Boolean> saveTeamSetting(@PathVariable Integer teamId, @RequestBody TeamSettingBean bean) {
        Optional<TeamInfo> team = contactService.getTeamById(teamId);
        if (team.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
        }
        try {
            team.get().setContactType(bean.getContactType());
            team.get().setTeamMail(bean.getDefaultMail());
            contactService.updateTeamSetting(team.get());
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Failed to update settings of team " + team.get().getTeamName(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @PutMapping("/{teamId}/fetch")
    public ResponseEntity<Boolean> fetchEmployeesByRole(@PathVariable Integer teamId) {
        Optional<TeamInfo> team = contactService.getTeamById(teamId);
        if (team.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
        }
        try {
            memberService.fetchEmployeesByRole(team.get());
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Failed to fetch employees by role " + team.get().getTeamName(), e);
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
            List<ModuleContact> contacts = contactService.getModuleContacts(module, memberCropId, team);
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
            logger.error("Failed to fetch auth for user " + memberCropId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Collections.emptyList());
        }
    }

    @PostMapping("/member/{memberCropId}")
    public ResponseEntity<Boolean> updateMemberContact(@RequestHeader String cropId, @PathVariable String memberCropId,
                                                       @RequestParam Integer team, @RequestParam String module,
                                                       @RequestBody List<MemberEntity> authConfig) {
        try {
            logger.info("[{}] Updating authorities for {}", cropId, memberCropId);
            List<Integer> authIdList = authConfig.stream()
                    .flatMap(me -> me.getAuthList().stream())
                    .filter(MemberAuth::getAuthorized)
                    .map(MemberAuth::getAuthId)
                    .toList();
            Optional<TeamUser> user = contactService.getTeamUser(memberCropId, team);
            if (user.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(false);
            }
            contactService.updateModuleContact(user.get(), module, authIdList);
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Failed to update authorities for user " + memberCropId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }
}
