package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.retirement.RetireWorkflow;
import com.ericsson.leaving.api.models.jpa.retirement.RetireWorkflowDef;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface RetireWorkflowDefRepository extends JpaRepository<RetireWorkflowDef, Integer> {
    // A workflow holds one def row per notification stage (CBC: 360/240/30, ENC: 180/60/30); the trigger stage is
    // the one whose leadDays equals the workflow's own itemLeadDays. Ordered by id in case of duplicate rows.
    @Query("SELECT d FROM RetireWorkflowDef d WHERE d.workflow = ?1 AND d.leadDays = ?2 ORDER BY d.id ASC LIMIT 1")
    Optional<RetireWorkflowDef> findByWorkflowAndLeadDays(RetireWorkflow workflow, Integer leadDays);

    // The stage sequence of a workflow, earliest window first. id breaks ties between same-leadDays rows (ENC has
    // two rows at 180), so the walk order and the resulting curStateDefId stay stable across runs.
    @Query("SELECT d FROM RetireWorkflowDef d WHERE d.workflow = ?1 ORDER BY d.leadDays DESC, d.id ASC")
    List<RetireWorkflowDef> findByWorkflowOrderByLeadDaysDescAscById(RetireWorkflow workflow);
}
