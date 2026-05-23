package com.att.tdp.issueflow.services;

import com.att.tdp.issueflow.model.dto.CreateTicketDTO;
import com.att.tdp.issueflow.model.dto.ImportTicketsResultDTO;
import com.att.tdp.issueflow.model.dto.TicketDTO;
import com.att.tdp.issueflow.model.dto.UpdateTicketDTO;
import com.att.tdp.issueflow.model.entity.Project;
import com.att.tdp.issueflow.model.entity.Ticket;
import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditEntityType;
import com.att.tdp.issueflow.model.enums.TicketPriority;
import com.att.tdp.issueflow.model.enums.TicketStatus;
import com.att.tdp.issueflow.model.enums.TicketType;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.repository.TicketDependencyRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Service responsible for ticket business logic.
 *
 * This service handles the main ticket lifecycle:
 * creation, retrieval, update, soft delete, restore, CSV import/export,
 * dependency validation, and audit logging.
 *
 * Important business rules enforced here:
 * - A DONE ticket cannot be updated.
 * - Ticket status can only move forward in the lifecycle.
 * - A ticket cannot move to DONE while it has unresolved blockers.
 * - Manual priority updates reset the auto-escalation overdue flag.
 * - When a ticket is created without an assignee, auto-assignment may select
 *   the least-loaded linked DEVELOPER.
 */
@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final TicketDependencyRepository ticketDependencyRepository;
    private final AutoAssignmentService autoAssignmentService;

    public TicketService(
            TicketRepository ticketRepository,
            ProjectRepository projectRepository,
            UserRepository userRepository,
            AuditLogService auditLogService,
            TicketDependencyRepository ticketDependencyRepository,
            AutoAssignmentService autoAssignmentService) {
        this.ticketRepository = ticketRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.ticketDependencyRepository = ticketDependencyRepository;
        this.autoAssignmentService = autoAssignmentService;
    }

    public List<TicketDTO> getTicketsByProjectId(String projectId) {
        projectRepository.findByIdAndDeletedFalse(projectId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found with id: " + projectId));

        return ticketRepository.findByProjectIdAndDeletedFalse(projectId)
                .stream()
                .map(TicketDTO::new)
                .toList();
    }

    public TicketDTO getTicketById(String ticketId) {
        Ticket ticket = findActiveTicketOrThrow(ticketId);
        return new TicketDTO(ticket);
    }

    /**
     * Creates a new ticket.
     *
     * If an assigneeId is provided, the ticket is assigned to that user.
     * If no assigneeId is provided, the auto-assignment service tries to assign
     * the ticket to the least-loaded linked DEVELOPER in the project.
     *
     * A regular CREATE audit log is always written.
     * If auto-assignment happens, an additional SYSTEM AUTO_ASSIGN audit log is written.
     *
     * @param createTicketDTO ticket creation request
     * @return the created ticket as a DTO
     */
    public TicketDTO createTicket(CreateTicketDTO createTicketDTO) {
        validateCreateTicketRequest(createTicketDTO);

        Project project = projectRepository.findByIdAndDeletedFalse(createTicketDTO.getProjectId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found with id: " + createTicketDTO.getProjectId()));

        User assignee = null;
        boolean autoAssigned = false;

        if (createTicketDTO.getAssigneeId() != null && !createTicketDTO.getAssigneeId().isBlank()) {
            assignee = userRepository.findById(createTicketDTO.getAssigneeId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Assignee user not found with id: " + createTicketDTO.getAssigneeId()));
        } else {
            assignee = autoAssignmentService
                    .selectAssigneeForProject(project.getId())
                    .orElse(null);

            autoAssigned = assignee != null;
        }

        Ticket ticket = new Ticket();
        ticket.setTitle(createTicketDTO.getTitle());
        ticket.setDescription(createTicketDTO.getDescription());
        ticket.setStatus(createTicketDTO.getStatus());
        ticket.setPriority(createTicketDTO.getPriority());
        ticket.setType(createTicketDTO.getType());
        ticket.setProject(project);
        ticket.setAssignee(assignee);
        ticket.setDueDate(createTicketDTO.getDueDate());
        ticket.setOverdue(false);
        ticket.setDeleted(false);

        Ticket savedTicket = ticketRepository.save(ticket);

        auditLogService.logUserAction(
                AuditAction.CREATE,
                AuditEntityType.TICKET,
                savedTicket.getId());

        if (autoAssigned) {
            auditLogService.logSystemAction(
                    AuditAction.AUTO_ASSIGN,
                    AuditEntityType.TICKET,
                    savedTicket.getId());
        }

        return new TicketDTO(savedTicket);
    }

    /**
     * Updates an existing active ticket.
     *
     * This method enforces ticket lifecycle rules:
     * - DONE tickets cannot be updated.
     * - Status cannot move backwards.
     * - A ticket cannot become DONE if it has unresolved blockers.
     *
     * Manual priority changes also clear the overdue flag so that the next
     * escalation cycle can re-evaluate the ticket from the new priority.
     *
     * @param ticketId id of the ticket to update
     * @param updateTicketDTO fields to update
     */
    public void updateTicket(String ticketId, UpdateTicketDTO updateTicketDTO) {
        Ticket ticket = findActiveTicketOrThrow(ticketId);

        if (ticket.getStatus() == TicketStatus.DONE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A DONE ticket cannot be updated");
        }

        if (updateTicketDTO.getStatus() != null) {
            validateStatusTransition(ticket.getStatus(), updateTicketDTO.getStatus());

            if (updateTicketDTO.getStatus() == TicketStatus.DONE) {
                validateTicketHasNoUnresolvedBlockers(ticket.getId());
            }

            ticket.setStatus(updateTicketDTO.getStatus());
        }

        if (updateTicketDTO.getTitle() != null) {
            if (updateTicketDTO.getTitle().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticket title cannot be blank");
            }

            ticket.setTitle(updateTicketDTO.getTitle());
        }

        if (updateTicketDTO.getDescription() != null) {
            ticket.setDescription(updateTicketDTO.getDescription());
        }

        if (updateTicketDTO.getPriority() != null) {
            ticket.setPriority(updateTicketDTO.getPriority());

            // Manual priority update resets auto-escalation state.
            ticket.setOverdue(false);
        }

        if (updateTicketDTO.getAssigneeId() != null) {
            if (updateTicketDTO.getAssigneeId().isBlank()) {
                ticket.setAssignee(null);
            } else {
                User assignee = userRepository.findById(updateTicketDTO.getAssigneeId())
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Assignee user not found with id: " + updateTicketDTO.getAssigneeId()));

                ticket.setAssignee(assignee);
            }
        }

        if (updateTicketDTO.getDueDate() != null) {
            ticket.setDueDate(updateTicketDTO.getDueDate());
        }

        ticketRepository.save(ticket);

        auditLogService.logUserAction(
                AuditAction.UPDATE,
                AuditEntityType.TICKET,
                ticket.getId());
    }

    /**
     * Ensures that a ticket can only move to DONE when all blocker tickets are resolved.
     *
     * A blocker is considered unresolved if its status is not DONE.
     *
     * @param ticketId id of the ticket being completed
     */
    private void validateTicketHasNoUnresolvedBlockers(String ticketId) {
        long unresolvedBlockers = ticketDependencyRepository
                .countByBlockedTicketIdAndBlockerTicketStatusNotAndBlockerTicketDeletedFalse(
                        ticketId,
                        TicketStatus.DONE);

        if (unresolvedBlockers > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Ticket cannot transition to DONE while it has unresolved blockers");
        }
    }

    /**
     * Soft-deletes a ticket.
     *
     * The ticket is not physically removed from the database.
     * Instead, it is marked as deleted and hidden from standard API responses.
     *
     * @param ticketId id of the ticket to soft-delete
     */
    public void softDeleteTicket(String ticketId) {
        Ticket ticket = findActiveTicketOrThrow(ticketId);

        ticket.setDeleted(true);
        ticketRepository.save(ticket);

        auditLogService.logUserAction(
                AuditAction.DELETE,
                AuditEntityType.TICKET,
                ticket.getId());
    }

    /**
     * Exports all active tickets for a project to CSV.
     *
     * The CSV includes the fields required by the assignment:
     * id, title, description, status, priority, type, and assigneeId.
     * Apache Commons CSV is used so commas and quotes inside field values
     * are handled correctly.
     *
     * @param projectId id of the project whose tickets should be exported
     * @return CSV content as a string
     */
    public String exportTicketsToCsv(String projectId) {
        List<TicketDTO> tickets = getTicketsByProjectId(projectId);

        try {
            StringWriter writer = new StringWriter();

            try (CSVPrinter csvPrinter = new CSVPrinter(
                    writer,
                    CSVFormat.DEFAULT.builder()
                            .setHeader("id", "title", "description", "status", "priority", "type", "assigneeId")
                            .build())) {
                for (TicketDTO ticket : tickets) {
                    csvPrinter.printRecord(
                            ticket.getId(),
                            ticket.getTitle(),
                            ticket.getDescription(),
                            ticket.getStatus(),
                            ticket.getPriority(),
                            ticket.getType(),
                            ticket.getAssigneeId());
                }
            }

            return writer.toString();

        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to export tickets to CSV");
        }
    }

    /**
     * Imports tickets from a CSV file into a target project.
     *
     * Each valid row creates a ticket.
     * Invalid rows are skipped and reported in the returned summary.
     * The method returns how many rows were created, how many failed,
     * and the error messages for failed rows.
     *
     * @param file uploaded CSV file
     * @param projectId target project id
     * @return import summary with created count, failed count, and errors
     */
    public ImportTicketsResultDTO importTicketsFromCsv(MultipartFile file, String projectId) {
        Project project = projectRepository.findByIdAndDeletedFalse(projectId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found with id: " + projectId));

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV file is required");
        }

        int created = 0;
        int failed = 0;
        List<String> errors = new ArrayList<>();

        try (
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            Iterable<CSVRecord> records = CSVFormat.DEFAULT.builder()
                    .setHeader()
                    .setSkipHeaderRecord(true)
                    .build()
                    .parse(reader);

            for (CSVRecord record : records) {
                try {
                    Ticket ticket = new Ticket();

                    ticket.setTitle(getRequiredCsvValue(record, "title"));
                    ticket.setDescription(getOptionalCsvValue(record, "description"));
                    ticket.setStatus(TicketStatus.valueOf(getRequiredCsvValue(record, "status")));
                    ticket.setPriority(TicketPriority.valueOf(getRequiredCsvValue(record, "priority")));
                    ticket.setType(TicketType.valueOf(getRequiredCsvValue(record, "type")));
                    ticket.setProject(project);
                    ticket.setDeleted(false);
                    ticket.setOverdue(false);

                    String assigneeId = getOptionalCsvValue(record, "assigneeId");

                    if (assigneeId != null && !assigneeId.isBlank()) {
                        User assignee = userRepository.findById(assigneeId)
                                .orElseThrow(() -> new IllegalArgumentException(
                                        "Assignee user not found with id: " + assigneeId));

                        ticket.setAssignee(assignee);
                    }

                    // The required CSV export format does not include dueDate,
                    // so imported tickets currently do not set dueDate.
                    Ticket savedTicket = ticketRepository.save(ticket);

                    auditLogService.logUserAction(
                            AuditAction.IMPORT,
                            AuditEntityType.TICKET,
                            savedTicket.getId());

                    created++;

                } catch (Exception e) {
                    failed++;
                    errors.add("Row " + record.getRecordNumber() + ": " + e.getMessage());
                }
            }

            return new ImportTicketsResultDTO(created, failed, errors);

        } catch (Exception e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Failed to read CSV file: " + e.getMessage());
        }
    }

    private Ticket findActiveTicketOrThrow(String ticketId) {
        return ticketRepository.findByIdAndDeletedFalse(ticketId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ticket not found with id: " + ticketId));
    }

    private void validateCreateTicketRequest(CreateTicketDTO createTicketDTO) {
        if (createTicketDTO.getTitle() == null || createTicketDTO.getTitle().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticket title is required");
        }

        if (createTicketDTO.getStatus() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticket status is required");
        }

        if (createTicketDTO.getPriority() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticket priority is required");
        }

        if (createTicketDTO.getType() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ticket type is required");
        }

        if (createTicketDTO.getProjectId() == null || createTicketDTO.getProjectId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project id is required");
        }
    }

    /**
     * Validates that ticket status only moves forward.
     *
     * The expected lifecycle order is:
     * TO DO -> IN_PROGRESS -> IN_REVIEW -> DONE.
     *
     * @param currentStatus current ticket status
     * @param newStatus requested new status
     */
    private void validateStatusTransition(TicketStatus currentStatus, TicketStatus newStatus) {
        if (newStatus.ordinal() < currentStatus.ordinal()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Ticket status cannot move backwards");
        }
    }

    private String getRequiredCsvValue(CSVRecord record, String fieldName) {
        String value = getOptionalCsvValue(record, fieldName);

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required field: " + fieldName);
        }

        return value.trim();
    }

    private String getOptionalCsvValue(CSVRecord record, String fieldName) {
        if (!record.isMapped(fieldName)) {
            return null;
        }

        String value = record.get(fieldName);

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    /**
     * Returns only soft-deleted tickets for a given project.
     *
     * This supports the ADMIN-only deleted tickets endpoint.
     *
     * @param projectId id of the project
     * @return deleted tickets for the project
     */
    public List<TicketDTO> getDeletedTicketsByProjectId(String projectId) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found with id: " + projectId));

        return ticketRepository.findByProjectIdAndDeletedTrue(projectId)
                .stream()
                .map(TicketDTO::new)
                .toList();
    }

    /**
     * Restores a soft-deleted ticket.
     *
     * A ticket cannot be restored while its parent project is still deleted,
     * because standard ticket APIs only expose tickets under active projects.
     *
     * @param ticketId id of the deleted ticket to restore
     */
    public void restoreTicket(String ticketId) {
        Ticket ticket = ticketRepository.findByIdAndDeletedTrue(ticketId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Deleted ticket not found with id: " + ticketId));

        if (ticket.getProject().isDeleted()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot restore ticket while its project is deleted");
        }

        ticket.setDeleted(false);
        ticketRepository.save(ticket);

        auditLogService.logUserAction(
                AuditAction.RESTORE,
                AuditEntityType.TICKET,
                ticket.getId());
    }
}