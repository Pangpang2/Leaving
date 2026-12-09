package com.ericsson.leaving.api.services.listeners;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.validation.Validator;

import com.ericsson.leaving.api.models.RowError;
import com.ericsson.leaving.api.models.jpa.ContentShort;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.retire.RetireSourceImportRequest;
import com.ericsson.leaving.api.services.RegionGroupService;
import com.ericsson.leaving.api.services.utils.GraphUtil;

public class RetireSourceImportListener extends BaseImportListener<RetireSourceImportRequest> {
    private final List<RetireSourceImportRequest> data = new ArrayList<>();
    private final Set<String> seenCropIds = new HashSet<>();
    private final List<String> legalOptions;
    private final List<String> contractOptions;
    private final List<String> cityOptions;
    private final List<RegionGroup> currentGroups;

    private final RegionGroupService groupService;
    private final GraphUtil graphUtil;

    public RetireSourceImportListener(Validator validator, GraphUtil graphUtil,
                                      RegionGroupService groupService, List<RegionGroup> currentGroups,
                                      List<ContentShort> legalEntities,
                                      List<ContentShort> contractTypes,
                                      List<ContentShort> cites) {
        super(validator);
        this.groupService = groupService;
        this.graphUtil = graphUtil;
        this.legalOptions = legalEntities.stream().map(ContentShort::getContent).toList();
        this.contractOptions = contractTypes.stream().map(ContentShort::getContent).toList();
        this.cityOptions = cites.stream().map(ContentShort::getContent).toList();
        this.currentGroups = currentGroups;
    }

    @Override
    protected void parseDataRow(RetireSourceImportRequest excelRow, RowError rowError) {
        if (rowError.hasError()) {
            // bean validation already rejected this row, mandatory fields may be null
            return;
        }

        // check on employee ID
        String cropId = excelRow.getCropId().trim().toUpperCase();
        if (!seenCropIds.add(cropId)) {
            rowError.addValueError("Employee ID", "Duplicate employee: " + cropId);
        } else if (null == graphUtil.findUserByCropId(cropId)) {
            rowError.addValueError("Employee ID", "Unknown or invalid employee: " + cropId);
        } else {
            RegionGroup homeGroup = groupService.getHomeGroup(cropId);
            if (homeGroup == null || currentGroups.stream().noneMatch(g -> Objects.equals(g.getId(), homeGroup.getId()))) {
                rowError.addValueError("Employee ID", "Employee doesn't belong to your region groups: " + cropId);
            }
        }

        // check on contract type
        String legalName = "";
        for (String legal : legalOptions) {
            if (legal.equalsIgnoreCase(excelRow.getLegalEntity().trim())) {
                legalName = legal;
                break;
            }
        }
        if (legalName.isBlank()) {
            rowError.addValueError("Legal Entity", "Unknown or invalid legal entity: " + excelRow.getLegalEntity());
        }

        // check on contract type
        String contractName = "";
        for (String ct : contractOptions) {
            if (ct.equalsIgnoreCase(excelRow.getContractType().trim())) {
                contractName = ct;
                break;
            }
        }
        if (contractName.isBlank()) {
            rowError.addValueError("Contract Type", "Unknown or invalid contract type: " + excelRow.getContractType());
        }

        // check on city/location
        String cityName = "";
        for (String city : cityOptions) {
            if (city.equalsIgnoreCase(excelRow.getLocation().trim())) {
                cityName = city;
                break;
            }
        }
        if (cityName.isBlank()) {
            rowError.addValueError("Location", "Unknown or invalid location: " + excelRow.getLocation());
        }

        if (!rowError.hasError()) {
            RetireSourceImportRequest cleaned = new RetireSourceImportRequest();
            cleaned.setEmployeeNumber(excelRow.getEmployeeNumber());
            cleaned.setCropId(cropId);
            cleaned.setEmployeeName(excelRow.getEmployeeName());
            cleaned.setContractType(contractName);
            cleaned.setDateOfBirth(excelRow.getDateOfBirth());
            cleaned.setLegalRetireDate(excelRow.getLegalRetireDate());
            cleaned.setLatestRetireDate(excelRow.getLatestRetireDate());
            cleaned.setIdentity(excelRow.getIdentity());
            cleaned.setGender(excelRow.getGender());
            cleaned.setLegalEntity(legalName);
            cleaned.setLocation(cityName);
            data.add(cleaned);
        }
    }

    public List<RetireSourceImportRequest> getData() {
        return data;
    }
}
