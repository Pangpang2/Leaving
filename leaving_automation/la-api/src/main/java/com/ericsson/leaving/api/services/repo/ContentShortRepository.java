package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.ContentShort;
import com.ericsson.leaving.api.models.jpa.RegionGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ContentShortRepository extends JpaRepository<ContentShort, Integer> {
    List<ContentShort> findByContentTypeAndGroup(Integer contentType, RegionGroup group);
    @Query("SELECT cs FROM ContentShort cs WHERE cs.content=?1 AND cs.contentType=0 AND cs.group.region=?2")
    Optional<ContentShort> findByLegalEntityAndGroupRegion(String legalEntity, String region);
}
