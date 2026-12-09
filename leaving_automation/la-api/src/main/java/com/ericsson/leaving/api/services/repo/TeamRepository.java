package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.TeamInfo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TeamRepository extends JpaRepository<TeamInfo, Integer> {
    Optional<TeamInfo> findByTeamName(String name);
}
