package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.Workflow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface WorkflowRepository extends JpaRepository<Workflow, Integer> {
    @Query("SELECT wf FROM Workflow wf WHERE wf.legalEntity.id=?1 AND wf.contractType.id=?2 AND wf.leavingReason.id=?3")
    Optional<Workflow> findWorkflow(Integer legalEntityId, Integer contractTypeId, Integer leaveReasonId);
}
