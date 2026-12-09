package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.RequestInfo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface RequestRepository extends JpaRepository<RequestInfo, Integer> {
    @Query("SELECT req FROM RequestInfo req WHERE req.employee.cropId=?1 ORDER BY req.createdTime DESC")
    List<RequestInfo> findByCropId(String cropId);
    @Query("SELECT req FROM RequestInfo req WHERE req.status in ?1")
    List<RequestInfo> findByStatus(List<Integer> statusList);
    @Query("SELECT req FROM RequestInfo req WHERE req.messageReceived <> null ORDER BY req.messageReceived DESC LIMIT 1")
    Optional<RequestInfo> findLastSyncedRequest();
}
