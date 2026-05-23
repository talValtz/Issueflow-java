package com.att.tdp.issueflow.services;

import com.att.tdp.issueflow.model.dto.AttachmentDTO;
import com.att.tdp.issueflow.model.entity.Attachment;
import com.att.tdp.issueflow.model.entity.Ticket;
import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditEntityType;
import com.att.tdp.issueflow.repository.AttachmentRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.UUID;

@Service
public class AttachmentService {

    private static final long MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024;

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/png",
            "image/jpeg",
            "application/pdf",
            "text/plain"
    );

    private final AttachmentRepository attachmentRepository;
    private final TicketRepository ticketRepository;
    private final AuditLogService auditLogService;

    private final Path storageDirectory = Paths.get("uploads", "attachments");

    public AttachmentService(
            AttachmentRepository attachmentRepository,
            TicketRepository ticketRepository,
            AuditLogService auditLogService
    ) {
        this.attachmentRepository = attachmentRepository;
        this.ticketRepository = ticketRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public AttachmentDTO uploadAttachment(String ticketId, MultipartFile file) {
        Ticket ticket = ticketRepository.findByIdAndDeletedFalse(ticketId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ticket not found with id: " + ticketId
                ));

        validateFile(file);

        String originalFilename = sanitizeFilename(file.getOriginalFilename());
        String storedFilename = UUID.randomUUID() + "-" + originalFilename;

        try {
            Files.createDirectories(storageDirectory);

            Path targetPath = storageDirectory.resolve(storedFilename).normalize();

            Files.copy(
                    file.getInputStream(),
                    targetPath,
                    StandardCopyOption.REPLACE_EXISTING
            );

            Attachment attachment = new Attachment();
            attachment.setTicket(ticket);
            attachment.setFilename(originalFilename);
            attachment.setContentType(file.getContentType());
            attachment.setFileSize(file.getSize());
            attachment.setStoragePath(targetPath.toString());
            attachment.setDeleted(false);

            Attachment savedAttachment = attachmentRepository.save(attachment);

            auditLogService.logUserAction(
                    AuditAction.CREATE,
                    AuditEntityType.ATTACHMENT,
                    savedAttachment.getId()
            );

            return new AttachmentDTO(savedAttachment);

        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to store attachment"
            );
        }
    }

    @Transactional
    public void deleteAttachment(String ticketId, String attachmentId) {
        ticketRepository.findByIdAndDeletedFalse(ticketId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ticket not found with id: " + ticketId
                ));

        Attachment attachment = attachmentRepository
                .findByIdAndTicketIdAndDeletedFalse(attachmentId, ticketId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Attachment not found with id: " + attachmentId
                ));

        attachment.setDeleted(true);
        attachmentRepository.save(attachment);

        auditLogService.logUserAction(
                AuditAction.DELETE,
                AuditEntityType.ATTACHMENT,
                attachment.getId()
        );
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File is required"
            );
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File size exceeds 10 MB"
            );
        }

        String contentType = file.getContentType();

        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "File type is not allowed"
            );
        }
    }

    private String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "attachment";
        }

        return Paths.get(filename).getFileName().toString();
    }
}