package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.model.entity.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AttachmentRepository extends JpaRepository<Attachment, String> {

    Optional<Attachment> findByIdAndTicketIdAndDeletedFalse(
            String attachmentId,
            String ticketId
    );
}