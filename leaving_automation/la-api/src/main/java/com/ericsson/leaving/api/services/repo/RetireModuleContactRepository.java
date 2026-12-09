package com.ericsson.leaving.api.services.repo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ericsson.leaving.api.models.jpa.retirement.RetireModule;
import com.ericsson.leaving.api.models.jpa.retirement.RetireModuleContact;

public interface RetireModuleContactRepository extends JpaRepository<RetireModuleContact, Integer> {
    List<RetireModuleContact> findByModule(RetireModule module);
}
