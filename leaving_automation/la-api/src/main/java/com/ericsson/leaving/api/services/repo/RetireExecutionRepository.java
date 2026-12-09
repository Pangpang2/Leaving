package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.retirement.RetireExecution;
import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.jpa.retirement.RetireWorkflowDef;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RetireExecutionRepository extends JpaRepository<RetireExecution, Integer> {
    Optional<RetireExecution> findByItemAndWorkflowDef(RetireItem item, RetireWorkflowDef def);
    Optional<RetireExecution> findByInstanceId(String instanceId);
}
