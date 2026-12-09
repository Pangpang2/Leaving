package com.ericsson.leaving.api.services.repo;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.ericsson.leaving.api.models.jpa.retirement.RetireTeamUser;

public interface RetireUserRepository extends JpaRepository<RetireTeamUser, Integer> {
    @Query("SELECT tu FROM RetireTeamUser tu WHERE tu.employee.cropId=?1 AND tu.team.id=?2")
    Optional<RetireTeamUser> findByCropIdAndTeam(String cropId, Integer teamId);
}
