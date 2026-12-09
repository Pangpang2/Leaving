package com.ericsson.leaving.api.services.repo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.retirement.RetireWorkflow;

public interface RetireWorkflowRepository extends JpaRepository<RetireWorkflow, Integer> {
    List<RetireWorkflow> findByGroup(RegionGroup group);
}
