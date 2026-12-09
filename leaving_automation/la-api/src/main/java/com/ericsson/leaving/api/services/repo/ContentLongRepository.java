package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.ContentLong;
import com.ericsson.leaving.api.models.jpa.RegionGroup;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ContentLongRepository extends JpaRepository<ContentLong, Integer> {
    Optional<ContentLong> findByContentKeyAndGroup(String contentKey, RegionGroup group);
}
