package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.retirement.RetireNoticeRule;
import com.ericsson.leaving.api.models.jpa.retirement.RetireWorkflowDef;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RetireNoticeRuleRepository extends JpaRepository<RetireNoticeRule, Integer> {
    List<RetireNoticeRule> findByWorkflowDef(RetireWorkflowDef def);
}
