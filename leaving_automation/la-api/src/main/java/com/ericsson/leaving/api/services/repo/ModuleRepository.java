package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.ModuleInfo;
import com.ericsson.leaving.api.models.jpa.RegionGroup;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ModuleRepository extends JpaRepository<ModuleInfo, Integer> {
    Optional<ModuleInfo> findByProcessIdAndGroup(String processId, RegionGroup group);
    // @Query("SELECT mi FROM ModuleInfo mi WHERE mi.configurable=?1 ORDER BY mi.order ASC")
    List<ModuleInfo> findByConfigurableAndGroupOrderByOrder(Boolean configurable, RegionGroup group);
}
