package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.retirement.RetireModule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RetireModuleRepository extends JpaRepository<RetireModule, Integer> {
    Optional<RetireModule> findByProcessIdAndGroup(String processId, RegionGroup group);
}
