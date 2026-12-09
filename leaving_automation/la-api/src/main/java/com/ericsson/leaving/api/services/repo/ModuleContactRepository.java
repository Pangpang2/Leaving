package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.ModuleContact;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModuleContactRepository extends JpaRepository<ModuleContact, Integer> {
}
