package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.RegionGroup;
import com.ericsson.leaving.api.models.jpa.retirement.RetireTeam;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface RetireTeamRepository extends JpaRepository<RetireTeam, Integer> {

    @Query("SELECT rt FROM RetireTeam rt WHERE rt.group = ?1 AND rt.teamName IN ?2")
    List<RetireTeam> findByGroupAndTeamNames(RegionGroup group, List<String> teamNames);

    List<RetireTeam> findByGroup(RegionGroup group);
}
