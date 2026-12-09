package com.ericsson.leaving.api.controllers;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.ericsson.leaving.api.models.ImportResultResponse;
import com.ericsson.leaving.api.models.RowError;
import com.ericsson.leaving.api.models.SearchResponse;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import com.ericsson.leaving.api.models.retire.RetireSourceCreateBean;
import com.ericsson.leaving.api.models.retire.RetireSourceDetails;
import com.ericsson.leaving.api.models.retire.RetireSourceUpdateBean;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.RetireSourceService;

@RestController
@RequestMapping("/retire/sources")
public class RetireSourceController {

    private final Logger logger = LoggerFactory.getLogger(RetireSourceController.class);

    private final RetireSourceService sourceService;
    private final RegionGroupService groupService;

    public RetireSourceController(RetireSourceService sourceService, RegionGroupService groupService) {
        this.sourceService = sourceService;
        this.groupService = groupService;
    }

    @GetMapping
    public ResponseEntity<SearchResponse<RetireSource>> getSourceList(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role,
            @RequestParam(required = false, defaultValue = "true") Boolean activeOnly,
            @RequestParam(required = false) String cropIds,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate legalRetireDateFrom,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate legalRetireDateTo,
            @RequestParam(required = false, defaultValue = "0") Integer page,
            @RequestParam(required = false, defaultValue = "50") Integer pageSize) {
        SearchResponse<RetireSource> response = new SearchResponse<>();
        try {
            List<RegionGroup> userGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);
            List<RetireSource> matches = sourceService.getSources(userGroups, activeOnly, cropIds,
                    legalRetireDateFrom, legalRetireDateTo);
            response.setTotal(matches.size());

            // apply pagination
            page = page < 0 ? 0 : page;
            int startIndex = page * pageSize;
            matches = matches.subList(startIndex, Math.min(startIndex + pageSize, matches.size()));
            if (matches.isEmpty()) {
                return ResponseEntity.ok(response);
            }
            response.setResults(matches);

            return ResponseEntity.ok(response);
        }catch (Exception e) {
            logger.error("Failed to retrieve source list!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<RetireSourceDetails> getSource(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role,
            @PathVariable Integer id) {
        try {
            List<RegionGroup> userGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);
            return ResponseEntity.ok(sourceService.getSourceDetails(userGroups, id));
        } catch (Exception e) {
            logger.error("Failed to retrieve source details!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    // The four mutating endpoints below answer a business rejection with 404 carrying the reason as the
    // body, mirroring PUT/DELETE on /retire/items, so the dialogs can show the service's own wording
    // instead of a generic failure. Anything else stays a 500.
    @PostMapping
    public ResponseEntity<String> createSingleSource(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role,
            @Validated @RequestBody RetireSourceCreateBean bean) {
        try {
            List<RegionGroup> userGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);
            return ResponseEntity.ok(sourceService.createSource(cropId, userGroups, bean));
        } catch (RuntimeException re) {
            logger.error("Rejected creating retirement source!", re);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(re.getMessage());
        } catch (Exception e) {
            logger.error("Failed to create retirement source!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<String> updateSource(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role,
            @PathVariable Integer id,
            @Validated @RequestBody RetireSourceUpdateBean bean) {
        try {
            List<RegionGroup> userGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);
            return ResponseEntity.ok(sourceService.updateSource(cropId, userGroups, id, bean));
        } catch (RuntimeException re) {
            logger.error("Rejected updating retirement source!", re);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(re.getMessage());
        } catch (Exception e) {
            logger.error("Failed to update source!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    // Object rather than Boolean: a scan answers true/false, but a rejection has to carry its reason.
    // The success body is unchanged, so callers still compare the response against true.
    @PostMapping("/{id}/scan")
    public ResponseEntity<Object> scanSource(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role,
            @PathVariable Integer id) {
        try {
            List<RegionGroup> userGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);
            return ResponseEntity.ok(sourceService.scanSource(cropId, userGroups, id));
        } catch (RuntimeException re) {
            logger.error("Rejected scanning retirement source!", re);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(re.getMessage());
        } catch (Exception e) {
            logger.error("Failed to scan source!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportResultResponse<String>> importSources(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role,
            @RequestPart("file") MultipartFile file) throws IOException {
        try {
            List<RegionGroup> userGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);
            return ResponseEntity.ok(sourceService.importSources(cropId, userGroups, file));
        } catch (Exception e) {
            logger.error("Failed to import sources!", e);
            RowError error = new RowError(0);
            error = error.addValueError("General", e.getMessage());
            ImportResultResponse<String> response = new ImportResultResponse<>();
            response.setErrors(List.of(error));
            return ResponseEntity.ok(response);
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> cancelSource(
            @RequestHeader String cropId,
            @RequestParam(required = false) String role,
            @PathVariable Integer id,
            @RequestParam(required = false) String reason) {
        try {
            List<RegionGroup> userGroups = groupService.getRegionGroups(cropId.toUpperCase(), role);
            return ResponseEntity.ok(sourceService.cancelSource(cropId, userGroups, id, reason));
        } catch (RuntimeException re) {
            logger.error("Rejected cancelling retirement source!", re);
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(re.getMessage());
        } catch (Exception e) {
            logger.error("Failed to cancel source!", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(null);
        }
    }
}
