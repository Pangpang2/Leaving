package com.ericsson.leaving.api.controllers;

import com.ericsson.leaving.api.models.MetadataAvailabilityBean;
import com.ericsson.leaving.api.models.MetadataEntity;
import com.ericsson.leaving.api.models.OverdueSetting;
import com.ericsson.leaving.api.models.jpa.*;
import com.ericsson.leaving.api.services.ContactService;
import com.ericsson.leaving.api.services.ContentService;
import com.ericsson.leaving.api.services.MemberService;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.RequestService;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/contents")
public class ContentController {

    private final Logger logger = LoggerFactory.getLogger(ContentController.class);

    private final MemberService memberService;
    private final RequestService requestService;
    private final ContactService contactService;
    private final ContentService contentService;
    private final RegionGroupService groupService;

    public ContentController(MemberService memberService, RequestService requestService,
                             ContactService contactService, ContentService contentService,
                             RegionGroupService groupService) {
        this.memberService = memberService;
        this.requestService = requestService;
        this.contactService = contactService;
        this.contentService = contentService;
        this.groupService = groupService;
    }

    @GetMapping("/reminders")
    public ResponseEntity<String> getReminderContent(
            @RequestHeader String cropId,
            @RequestParam Integer stage,
            @RequestParam(required = false) String role) {
        try {
            RegionGroup userGroup = groupService.getRegionGroup(cropId.toUpperCase(), role);
            String content = contentService.getReminder("reminder" + stage, userGroup);
            if (StringUtils.isEmpty(content)) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("");
            } else {
                return ResponseEntity.ok(content);
            }
        } catch (Exception e) {
            logger.error("Unable to get reminder content with key reminder" + stage, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("");
        }
    }

    @PostMapping("/reminders")
    public ResponseEntity<Boolean> updateReminderContent(
            @RequestHeader String cropId,
            @RequestParam Integer stage,
            @RequestParam(required = false) String role,
            @RequestBody String reminder) {
        logger.info("{} is updating reminder content reminder{}", cropId, stage);
        try {
            RegionGroup userGroup = groupService.getRegionGroup(cropId.toUpperCase(), role);
            contentService.updateReminder("reminder" + stage, userGroup, reminder);
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Unable to update reminder content with key reminder" + stage, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @GetMapping("/privacy")
    public ResponseEntity<String> getPrivacyContent(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role) {
        try {
            RegionGroup userGroup = groupService.getRegionGroup(cropId.toUpperCase(), role);
            String content = contentService.getPrivacyPolicy(userGroup);
            if (StringUtils.isEmpty(content)) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("");
            } else {
                return ResponseEntity.ok(content);
            }
        } catch (Exception e) {
            logger.error("Unable to get privacy content", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("");
        }
    }

    @PostMapping("/privacy")
    public ResponseEntity<Boolean> updatePrivacyContent(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role,
            @RequestBody String privacy) {
        logger.info("{} is updating privacy notice content", cropId);
        try {
            RegionGroup userGroup = groupService.getRegionGroup(cropId.toUpperCase(), role);
            contentService.updatePrivacyPolicy(privacy, userGroup);
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Unable to update privacy content", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @GetMapping("/letter")
    public ResponseEntity<String> getResignationLetter(@RequestParam String cropId) {
        Optional<RequestInfo> request = requestService.getLatestRequest(cropId, false);
        return request.map(r -> ResponseEntity.ok(contentService.getResignationLetter(r, false)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(""));
    }

    @GetMapping("/invention")
    public ResponseEntity<String> getServiceInvention(@RequestHeader String cropId) {
        try {
            RegionGroup userGroup = groupService.getHomeGroup(cropId);
            String content = contentService.getServiceInvention(false, userGroup);
            if (StringUtils.isEmpty(content)) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("");
            } else {
                return ResponseEntity.ok(content);
            }
        } catch (Exception e) {
            logger.error("Unable to get service invention content", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("");
        }
    }

    @GetMapping("/delegate")
    public ResponseEntity<String> getDelegateReminder(@RequestHeader String cropId) {
        try {
            RegionGroup userGroup = groupService.getHomeGroup(cropId);
            String content = contentService.getDelegateReminder(userGroup);
            if (StringUtils.isEmpty(content)) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("");
            } else {
                return ResponseEntity.ok(content);
            }
        } catch (Exception e) {
            logger.error("Unable to get delegate reminder content", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("");
        }
    }

    @GetMapping("/cwt")
    public ResponseEntity<String> getCwtTemplate(@RequestHeader String cropId) {
        try {
            EmployeePI curUser = memberService.getEmployeeInfo(cropId.toUpperCase());
            Optional<TeamInfo> cwt = contactService.getTeamByName("cwt");
            if (cwt.isEmpty()) {
                logger.error("CWT is not configured as a team!");
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("");
            }
            String subject = "Check Pending Ticket";
            String content = contentService.getCwtTemplate(curUser);
            return ResponseEntity.ok(String.format("mailto:%s?subject=%s&body=%s",
                    cwt.get().getTeamMail(), subject, content));
        } catch (Exception e) {
            logger.error("Unable to get cwt mail template", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("");
        }
    }

    @GetMapping("/overdue/mail")
    public ResponseEntity<String> getOverdueMail(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role) {
        try {
            RegionGroup curGroup = groupService.getRegionGroup(cropId.toUpperCase(), role);
            String content = contentService.getRemindNoticeTemplate(curGroup);
            if (StringUtils.isEmpty(content)) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("");
            } else {
                return ResponseEntity.ok(content);
            }
        } catch (Exception e) {
            logger.error("Unable to get overdue mail", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("");
        }
    }

    @PostMapping("/overdue/mail")
    public ResponseEntity<Boolean> updateOverdueMail(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role,
            @RequestBody String content) {
        logger.info("{} is updating overdue mail content", cropId);
        try {
            RegionGroup userGroup = groupService.getRegionGroup(cropId.toUpperCase(), role);
            contentService.updateRemindNotice(content, userGroup);
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Unable to update overdue mail content", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @GetMapping("/overdue/settings")
    public ResponseEntity<List<OverdueSetting>> getOverdueSettings(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role) {
        try {
            List<OverdueSetting> settings = new ArrayList<>();
            RegionGroup curGroup = groupService.getRegionGroup(cropId.toUpperCase(), role);
            Pattern pattern = Pattern.compile("R(\\d+)/PT(\\d+)H");
            List<ModuleInfo> modules = contactService.getTeamModules(null);
            for (ModuleInfo module : modules) {
                if (!Objects.equals(module.getGroup().getId(), curGroup.getId())) {
                    continue;
                }

                OverdueSetting os = new OverdueSetting();
                os.setModuleId(module.getId());
                os.setModuleName(module.getName());
                Matcher matcher = pattern.matcher(module.getRemindTime());
                if (matcher.find()) {
                    os.setRepeat(Integer.parseInt(matcher.group(1)));
                    os.setHours(Integer.parseInt(matcher.group(2)));
                }
                settings.add(os);
            }
            return ResponseEntity.ok(settings);
        } catch (Exception e) {
            logger.error("Unable to get overdue settings", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Collections.emptyList());
        }
    }

    @PostMapping("/overdue/settings")
    public ResponseEntity<Boolean> updateOverdueSettings(@RequestHeader String cropId,
                                                         @RequestBody OverdueSetting settings) {
        logger.info("{} is updating overdue settings for module {}", cropId, settings.getModuleName());
        try {
            String expected = String.format("R%d/PT%dH", settings.getRepeat(), settings.getHours());
            contactService.updateModuleOverdue(settings.getModuleId(), expected);
            logger.info("Overdue updated to {}", expected);
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Failed to update overdue settings", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @GetMapping("/entities")
    public ResponseEntity<List<MetadataEntity>> getEntities(
            @RequestHeader String cropId,
            @RequestParam Integer type,
            @RequestParam(required = false, defaultValue = "true") Boolean availableOnly,
            @RequestParam(required = false) String role) {
        try {
            List<RegionGroup> regionGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);

            List<MetadataEntity> results = new ArrayList<>();
            for (RegionGroup regionGroup : regionGroups) {
                List<ContentShort> records = contentService.getMetadataList(type, regionGroup);
                if (Boolean.TRUE.equals(availableOnly)) {
                    records = records.stream().filter(ContentShort::getAvailable).toList();
                }
                for (ContentShort entity : records) {
                    MetadataEntity me = new MetadataEntity();
                    me.setId(entity.getId());
                    me.setContent(entity.getContent());
                    me.setGroupName(entity.getGroup().getGroupName());
                    me.setAvailable(entity.getAvailable());
                    me.setAuthMap(contentService.getMetadataAuthMap(entity, entity.getGroup()));
                    results.add(me);
                }
            }
            return ResponseEntity.ok(results);
        } catch (Exception e) {
            logger.error("Exception occurred getting metadata with type: " + type, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @PutMapping("/entities")
    public ResponseEntity<Boolean> addEntity(
            @RequestHeader String cropId, @RequestParam Integer type,
            @RequestParam(required = false) String role,
            @RequestBody MetadataEntity entity) {
        try {
            if (type != null && StringUtils.isNotEmpty(entity.getContent())) {
                RegionGroup regionGroup = groupService.getRegionGroup(cropId.toUpperCase(), role);

                contentService.addMetadata(type, entity.getContent(), regionGroup, entity.getAuthMap());
            }
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Exception occurred adding metadata with type: " + type, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @PostMapping("/entities/{entityId}")
    public ResponseEntity<Boolean> updateEntity(@PathVariable Integer entityId, @RequestParam(required = false) String role, @RequestBody MetadataEntity entity) {
        try {
            if (entityId != null && StringUtils.isNotEmpty(entity.getContent())) {
                contentService.updateMetadata(entityId, entity.getContent(), entity.getAuthMap());
            }
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Exception occurred updating metadata availability", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }

    @PostMapping("/entities/bulk")
    public ResponseEntity<Boolean> updateEntityAvailabilityInBulk(@RequestBody MetadataAvailabilityBean bean) {
        try {
            contentService.updateBulk(bean.getAvailable(), bean.getIdList());
            return ResponseEntity.ok(true);
        } catch (Exception e) {
            logger.error("Exception occurred updating metadata availability", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(false);
        }
    }
}
