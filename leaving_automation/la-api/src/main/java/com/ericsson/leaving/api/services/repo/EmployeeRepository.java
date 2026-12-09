package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.EmployeePI;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<EmployeePI, Integer> {
    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<EmployeePI> findByCropId(String cropId);
    List<EmployeePI> findByLineManagerCropId(String cropId);
}
