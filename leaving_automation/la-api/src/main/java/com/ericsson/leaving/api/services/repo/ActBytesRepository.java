package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.ActBytes;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActBytesRepository extends JpaRepository<ActBytes, String> {
}
