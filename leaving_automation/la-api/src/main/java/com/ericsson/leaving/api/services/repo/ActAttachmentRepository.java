package com.ericsson.leaving.api.services.repo;

import com.ericsson.leaving.api.models.jpa.ActAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActAttachmentRepository extends JpaRepository<ActAttachment, String> {
}
