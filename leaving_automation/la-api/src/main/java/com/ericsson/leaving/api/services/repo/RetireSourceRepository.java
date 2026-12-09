package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.enums.RetireSourceStateEnum;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.retirement.RetireSource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RetireSourceRepository extends JpaRepository<RetireSource, Integer> {
    List<RetireSource> findBySourceState(RetireSourceStateEnum state);

    List<RetireSource> findByWorkflowGroup(RegionGroup group);

    List<RetireSource> findByWorkflowGroupIn(List<RegionGroup> groups);
}
