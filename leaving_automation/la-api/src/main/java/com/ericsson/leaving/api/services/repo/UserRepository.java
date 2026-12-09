package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.TeamUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface UserRepository extends JpaRepository<TeamUser, Integer> {
    @Query("SELECT tu FROM TeamUser tu WHERE tu.employee.cropId=?1 AND tu.team.id=?2")
    Optional<TeamUser> findByCropIdAndTeam(String cropId, Integer teamId);
}
