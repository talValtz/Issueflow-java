package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.model.dto.AttachmentDTO;
import com.att.tdp.issueflow.services.AttachmentService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Controller responsible for managing ticket attachments.
 *
 * Attachments are uploaded and deleted through ticket-specific endpoints.
 * The actual validation and storage logic is handled inside AttachmentService.
 */
@RestController
@RequestMapping("/tickets/{ticketId}/attachments")
public class AttachmentController {

    private final AttachmentService attachmentService;

    /**
     * Creates the controller and injects the attachment service.
     *
     * @param attachmentService service that handles attachment business logic
     */
    public AttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    /**
     * Uploads a file attachment to a specific ticket.
     *
     * The request must be multipart/form-data and include a file field named "file".
     * The service validates the ticket, file size, file type, and stores the attachment metadata.
     *
     * @param ticketId id of the ticket that receives the attachment
     * @param file uploaded file from the request
     * @return metadata of the created attachment
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AttachmentDTO> uploadAttachment(
            @PathVariable String ticketId,
            @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(
                attachmentService.uploadAttachment(ticketId, file)
        );
    }

    /**
     * Deletes an attachment from a specific ticket.
     *
     * The service verifies that the attachment belongs to the given ticket
     * and performs the delete operation according to the application logic.
     *
     * @param ticketId id of the ticket that owns the attachment
     * @param attachmentId id of the attachment to delete
     * @return 200 OK if the attachment was deleted successfully
     */
    @DeleteMapping("/{attachmentId}")
    public ResponseEntity<Void> deleteAttachment(
            @PathVariable String ticketId,
            @PathVariable String attachmentId
    ) {
        attachmentService.deleteAttachment(ticketId, attachmentId);
        return ResponseEntity.ok().build();
    }
}