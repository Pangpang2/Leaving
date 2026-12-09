package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.AuthEntity;
import com.ericsson.leaving.api.models.jpa.RegionGroup;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface AuthEntityRepository extends JpaRepository<AuthEntity, Integer> {
    List<AuthEntity> findByLegalEntityId(Integer legalEntityId);
    List<AuthEntity> findByCityId(Integer cityId);
    @Query("SELECT ae FROM AuthEntity ae WHERE ae.legalEntity.group=?1")
    List<AuthEntity> findByRegionGroup(RegionGroup group);
}
