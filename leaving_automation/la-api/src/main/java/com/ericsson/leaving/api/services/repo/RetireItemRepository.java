package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.retirement.RetireItem;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface RetireItemRepository extends JpaRepository<RetireItem, Integer> {
    @Query("SELECT i FROM RetireItem i WHERE i.actualRetireDate IS NOT NULL AND i.completed = false")
    List<RetireItem> findActiveWithActualRetireDate();

    List<RetireItem> findBySourceOrderByCreateTimeAsc(RetireSource source);

    List<RetireItem> findBySourceEmployeeCropIdOrderByCreateTimeDesc(String cropId);

    // An employee may hold at most one live item: "In Progress" (not completed) or "Completed" (closed
    // without a void reason). A Cancelled record (completed with a void reason) never blocks.
    @Query("SELECT COUNT(i) FROM RetireItem i WHERE i.source.employee.cropId = :cropId " +
           "AND (i.completed = false OR i.voidReason IS NULL OR i.voidReason = '')")
    long countLiveByEmployeeCropId(String cropId);

    List<RetireItem> findByCompleted(Boolean completed);
}
