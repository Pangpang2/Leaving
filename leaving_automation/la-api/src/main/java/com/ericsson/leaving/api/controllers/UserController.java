package com.ericsson.leaving.api.controllers;

import com.ericsson.leaving.api.models.UserPI;
import com.ericsson.leaving.api.models.UserProfile;
import com.ericsson.leaving.api.models.jpa.EmployeePI;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.RequestInfo;
import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.services.MemberService;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.RequestService;
import com.ericsson.leaving.api.services.RetireItemService;
import com.ericsson.leaving.api.services.utils.AESUtil;
import com.ericsson.leaving.api.services.utils.GraphUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@RestController
@RequestMapping("/user")
public class UserController {
    private final Logger logger = LoggerFactory.getLogger(UserController.class);
    private final MemberService memberService;
    private final RequestService requestService;
    private final RegionGroupService groupService;
    private final RetireItemService retireItemService;
    private final AESUtil aesUtil;
    private final GraphUtil graphUtil;

    public UserController(MemberService memberService, RequestService requestService,
                          RegionGroupService groupService, RetireItemService retireItemService,
                          AESUtil aesUtil, GraphUtil graphUtil) {
        this.memberService = memberService;
        this.requestService = requestService;
        this.groupService = groupService;
        this.retireItemService = retireItemService;
        this.aesUtil = aesUtil;
        this.graphUtil = graphUtil;
    }

    @GetMapping("/{cropId}/egad")
    public ResponseEntity<JsonNode> getUserEgad(@PathVariable String cropId) {
        try {
            Map<String, String> attrMap = memberService.getEmployeeEgad(cropId.toUpperCase());
            ObjectNode node = (new ObjectMapper()).createObjectNode();
            for (Map.Entry<String, String> attr : attrMap.entrySet()) {
                node.put(attr.getKey(), attr.getValue());
            }
            return ResponseEntity.ok(node);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @GetMapping("/profile")
    public ResponseEntity<UserProfile> getUserProfile(
            @RequestHeader(name = "cropId") String userCropId,
            @RequestParam String cropId,
            @RequestParam(required = false) String objectId,
            @RequestParam(required = false) String role) {
        logger.info("Requesting user profile of {}.", cropId);
        try {
            memberService.setMemberObjectId(objectId);
            UserDetails auth = memberService.loadUserByUsername(cropId.toUpperCase());
            EmployeePI pi = memberService.getEmployeeInfo(cropId.toUpperCase());
            RegionGroup group = groupService.getHomeGroup(pi);

            if (role != null && !role.isBlank()) {
                List<RegionGroup> userGroups = groupService.getRegionGroups(userCropId.toUpperCase(), role);
                RegionGroup empGroup = groupService.getHomeGroup(pi);
                boolean allowed = empGroup != null && userGroups.stream()
                    .anyMatch(g -> Objects.equals(g.getId(), empGroup.getId()));
                if (!allowed) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(null);
                }
            }

            String salt = pi.getSalt();

            UserProfile profile = new UserProfile(cropId.toUpperCase(), auth.getAuthorities());
            profile.setEmpNum(pi.getEmployeeNumber());
            profile.setCropName(pi.getCropName());
            profile.setGroup(group.getGroupName().toUpperCase());
            profile.setCompany(pi.getCompany());
            profile.setName(pi.getName());
            profile.setIdNum(aesUtil.decode(pi.getIdNum(), salt));
            profile.setPhone(aesUtil.decode(pi.getPhone(), salt));
            profile.setEmail(aesUtil.decode(pi.getEmail(), salt));
            profile.setLineManager(pi.getLineManagerCropId());
            profile.setOrg(pi.getOrganization());
            profile.setCity(pi.getCity());
            Optional<RequestInfo> request = requestService.getLatestRequest(cropId.toUpperCase(), true);
            if (request.isPresent() && request.get().getStatus() > 0) {
                profile.setHasRequest(true);
            }
            Optional<RetireItem> retire = retireItemService.getLatestRequest(cropId.toUpperCase(), true);
            profile.setHasRetirement(retire.isPresent());
            
            return ResponseEntity.ok(profile);
        } catch (Exception e) {
            logger.error("Failed to get profile of user " + cropId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @PostMapping("/{cropId}/personal")
    public ResponseEntity<Boolean> updatePersonalInfo(@PathVariable String cropId,
                                                      @RequestBody UserPI userInfo) {
        logger.info(String.format("[%s] User is updating his personal info.", cropId));
        try {
            memberService.updateEmployeePI(cropId.toUpperCase(), userInfo);
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @PostMapping("/mail")
    public ResponseEntity<String> testEmailSend(@RequestParam String toMail) {
        try {
            graphUtil.sendOutboundEmail(
                java.util.List.of(toMail), null, "test email", "<h1>hello world!<//h1>"
            );
            return ResponseEntity.ok("Email sent successfully!");
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(e.getMessage());
        }
    }
}
