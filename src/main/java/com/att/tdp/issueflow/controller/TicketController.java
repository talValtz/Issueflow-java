package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.model.dto.CreateTicketDTO;
import com.att.tdp.issueflow.model.dto.ImportTicketsResultDTO;
import com.att.tdp.issueflow.model.dto.TicketDTO;
import com.att.tdp.issueflow.model.dto.UpdateTicketDTO;
import com.att.tdp.issueflow.services.TicketService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * REST Controller for ticket management operations.
 * 
 * Handles ticket lifecycle management including creation, retrieval, updating, deletion,
 * bulk import/export via CSV, and soft-delete with admin restore functionality.
 * 
 * Ticket Status Lifecycle: "TO DO" → IN_PROGRESS → IN_REVIEW → DONE
 * - Backward transitions are not allowed
 * - DONE tickets cannot be updated
 * - Auto-escalation increases priority if ticket is overdue
 * - Auto-assignment assigns ticket to least-loaded developer if no assignee specified
 * 
 * Endpoints:
 * - GET /tickets?projectId={id} - List active tickets in project
 * - GET /tickets/{id} - Get ticket by ID
 * - GET /tickets/export?projectId={id} - Export tickets to CSV
 * - GET /tickets/deleted?projectId={id} - List deleted tickets (ADMIN only)
 * - POST /tickets - Create new ticket
 * - POST /tickets/import - Import tickets from CSV
 * - PATCH /tickets/{id} - Update ticket status/priority
 * - DELETE /tickets/{id} - Soft-delete ticket
 * - POST /tickets/{id}/restore - Restore soft-deleted ticket (ADMIN only)
 * 
 * @author IssueFlow Team
 * @version 1.0
 */
@RestController
@RequestMapping("/tickets")
public class TicketController {

    private final TicketService ticketService;

    /**
     * Constructs TicketController with required TicketService.
     *
     * @param ticketService the ticket management service
     */
    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    /**
     * Retrieves all active (non-deleted) tickets in a project.
     *
     * @param projectId the project ID to filter tickets
     * @return ResponseEntity with list of TicketDTO objects
     * @throws EntityNotFoundException if project doesn't exist
     */
    @GetMapping
    public ResponseEntity<List<TicketDTO>> getTicketsByProjectId(@RequestParam String projectId) {
        return ResponseEntity.ok(ticketService.getTicketsByProjectId(projectId));
    }

    /**
     * Exports all active tickets in a project to CSV format.
     *
     * CSV columns: id, title, description, status, priority, type, assigneeId
     * Internal fields (deleted, version, createdAt, updatedAt) are not included.
     *
     * @param projectId the project to export
     * @return ResponseEntity with CSV file attachment
     *         Content-Type: text/csv
     *         Filename: tickets.csv
     * @throws EntityNotFoundException if project doesn't exist
     */
    @GetMapping("/export")
    public ResponseEntity<String> exportTickets(@RequestParam String projectId) {
        String csv = ticketService.exportTicketsToCsv(projectId);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"tickets.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }

    /**
     * Retrieves all soft-deleted tickets in a project.
     *
     * ADMIN-only endpoint. Non-admin users receive 403 Forbidden.
     *
     * @param projectId the project to list deleted tickets from
     * @return ResponseEntity with list of deleted TicketDTO objects
     * @throws EntityNotFoundException if project doesn't exist
     */
    @GetMapping("/deleted")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<TicketDTO>> getDeletedTicketsByProjectId(@RequestParam String projectId) {
        return ResponseEntity.ok(ticketService.getDeletedTicketsByProjectId(projectId));
    }

    /**
     * Imports tickets from a CSV file.
     *
     * File format (CSV):
     * - headers: id, title, description, status, priority, type, assigneeId
     * - Values must match enum constraints (status, priority, type)
     * 
     * Response includes count of successfully created tickets and error details
     * for failed rows.
     *
     * @param file the CSV file to import
     * @param projectId the target project for imported tickets
     * @return ResponseEntity with ImportTicketsResultDTO containing:
     *         - created: number of successfully imported tickets
     *         - failed: number of failed rows
     *         - errors: list of error messages with row numbers
     * @throws EntityNotFoundException if project doesn't exist
     * @throws BadRequestException if file is empty or invalid format
     */
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImportTicketsResultDTO> importTickets(
            @RequestParam("file") MultipartFile file,
            @RequestParam("projectId") String projectId
    ) {
        return ResponseEntity.ok(ticketService.importTicketsFromCsv(file, projectId));
    }

    /**
     * Retrieves a specific ticket by ID.
     *
     * @param ticketId the ticket ID
     * @return ResponseEntity with TicketDTO including:
     *         - All ticket fields
     *         - isOverdue flag indicating if ticket is overdue
     *         - Audit trail would be available via separate endpoint
     * @throws EntityNotFoundException if ticket not found
     */
    @GetMapping("/{ticketId}")
    public ResponseEntity<TicketDTO> getTicketById(@PathVariable String ticketId) {
        return ResponseEntity.ok(ticketService.getTicketById(ticketId));
    }

    /**
     * Creates a new ticket in a project.
     *
     * If no assignee is specified, the ticket is automatically assigned to
     * the least-loaded developer in the project (by open ticket count).
     *
     * Required fields:
     * - title: ticket title
     * - projectId: target project (must exist)
     * - description: optional 
     * - status: must start with ׳TO DO׳
     * - priority: LOW, MEDIUM, HIGH, or CRITICAL
     * - type: FEATURE, BUG, or IMPROVEMENT
     * - assigneeId: optional (leave null for auto-assignment)
     * - dueDate: optional (ISO-8601 format)
     *
     * @param createTicketDTO ticket creation details
     * @return ResponseEntity with created TicketDTO (includes generated ticket ID)
     * @throws BadRequestException if validation fails
     * @throws EntityNotFoundException if project or assignee not found
     */
    @PostMapping
    public ResponseEntity<TicketDTO> createTicket(@RequestBody CreateTicketDTO createTicketDTO) {
        return ResponseEntity.ok(ticketService.createTicket(createTicketDTO));
    }

    /**
     * Updates an existing ticket (status, priority, assignee, etc.).
     *
     * Validation rules:
     * - Status transitions must be forward only: TO DO → IN_PROGRESS → IN_REVIEW → DONE
     * - DONE tickets cannot be updated
     * - Cannot transition to DONE if ticket has unresolved blockers
     * - Manual priority changes clear the isOverdue flag
     *
     * @param ticketId the ticket to update
     * @param updateTicketDTO fields to update (partial update)
     * @return ResponseEntity with 200 OK
     * @throws EntityNotFoundException if ticket not found
     * @throws BadRequestException if validation fails (e.g., backward status transition)
     * @throws ConflictException if business rule violated (e.g., blocked ticket can't be marked DONE)
     */
    @PatchMapping("/{ticketId}")
    public ResponseEntity<Void> updateTicket(
            @PathVariable String ticketId,
            @RequestBody UpdateTicketDTO updateTicketDTO
    ) {
        ticketService.updateTicket(ticketId, updateTicketDTO);
        return ResponseEntity.ok().build();
    }

    /**
     * Soft-deletes a ticket from the system.
     *
     * Soft-deleted tickets:
     * - Hidden from GET /tickets endpoints
     * - Visible in GET /tickets/deleted (ADMIN only)
     * - Can be restored via POST /tickets/{id}/restore (ADMIN only)
     * - Remain in database for audit purposes
     *
     * @param ticketId the ticket to delete
     * @return ResponseEntity with 200 OK
     * @throws EntityNotFoundException if ticket not found
     */
    @DeleteMapping("/{ticketId}")
    public ResponseEntity<Void> softDeleteTicket(@PathVariable String ticketId) {
        ticketService.softDeleteTicket(ticketId);
        return ResponseEntity.ok().build();
    }

    /**
     * Restores a soft-deleted ticket back to active status.
     *
     * ADMIN-only endpoint. Non-admin users receive 403 Forbidden.
     * After restoration, the ticket appears in normal GET /tickets listings again.
     *
     * @param ticketId the ticket to restore
     * @return ResponseEntity with 200 OK
     * @throws EntityNotFoundException if ticket not found or not currently deleted
     * @throws AccessDeniedException if user is not ADMIN
     */
    @PostMapping("/{ticketId}/restore")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> restoreTicket(@PathVariable String ticketId) {
        ticketService.restoreTicket(ticketId);
        return ResponseEntity.ok().build();
    }
}