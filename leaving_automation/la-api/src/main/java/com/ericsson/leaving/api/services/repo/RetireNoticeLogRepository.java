package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.retirement.RetireExecution;
import com.ericsson.leaving.api.models.jpa.retirement.RetireNoticeLog;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RetireNoticeLogRepository extends JpaRepository<RetireNoticeLog, Integer> {
    List<RetireNoticeLog> findByExecution(RetireExecution execution);

    Optional<RetireNoticeLog> findByExecutionIdAndTemplateKey(Integer executionId, String templateKey);
}
