package com.ericsson.leaving.api.services;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import com.ericsson.leaving.api.models.ImportResultResponse;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import com.ericsson.leaving.api.models.retire.RetireSourceCreateBean;
import com.ericsson.leaving.api.models.retire.RetireSourceDetails;
import com.ericsson.leaving.api.models.retire.RetireSourceUpdateBean;

public interface RetireSourceService {
    List<RetireSource> getSources(List<RegionGroup> groups, Boolean activeOnly, String cropIds,
                                  LocalDate legalRetireDateFrom, LocalDate legalRetireDateTo);
    RetireSource getSource(List<RegionGroup> groups, Integer id);
    RetireSourceDetails getSourceDetails(List<RegionGroup> groups, Integer id);
    String createSource(String operator, List<RegionGroup> groups, RetireSourceCreateBean bean);
    String updateSource(String operator, List<RegionGroup> groups, Integer id, RetireSourceUpdateBean bean);
    boolean scanSource(String operator, List<RegionGroup> groups, Integer id);
    ImportResultResponse<String> importSources(String operator, List<RegionGroup> groups, MultipartFile file) throws IOException;
    String cancelSource(String operator, List<RegionGroup> groups, Integer id, String reason);
}
