package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.model.dto.CreateTicketDependencyDTO;
import com.att.tdp.issueflow.model.dto.TicketDTO;
import com.att.tdp.issueflow.model.dto.TicketDependencyDTO;
import com.att.tdp.issueflow.services.TicketDependencyService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller responsible for managing dependencies between tickets.
 *
 * A dependency means that one ticket is blocked by another ticket.
 * For example, if ticket A is blocked by ticket B, ticket A cannot be completed
 * until ticket B is resolved.
 */
@RestController
@RequestMapping("/tickets/{ticketId}/dependencies")
public class TicketDependencyController {

    private final TicketDependencyService ticketDependencyService;

    /**
     * Creates the controller and injects the ticket dependency service.
     *
     * @param ticketDependencyService service that handles dependency business logic
     */
    public TicketDependencyController(TicketDependencyService ticketDependencyService) {
        this.ticketDependencyService = ticketDependencyService;
    }

    /**
     * Adds a dependency to a ticket.
     *
     * The given ticket becomes blocked by the ticket provided in the request body.
     * Example request body:
     * {
     *   "blockedBy": "blocker-ticket-id"
     * }
     *
     * @param ticketId id of the ticket that is being blocked
     * @param createTicketDependencyDTO request body containing the blocker ticket id
     * @return metadata of the created dependency
     */
    @PostMapping
    public ResponseEntity<TicketDependencyDTO> addDependency(
            @PathVariable String ticketId,
            @Valid @RequestBody CreateTicketDependencyDTO createTicketDependencyDTO
    ) {
        return ResponseEntity.ok(
                ticketDependencyService.addDependency(ticketId, createTicketDependencyDTO)
        );
    }

    /**
     * Returns all tickets that block the given ticket.
     *
     * @param ticketId id of the blocked ticket
     * @return list of tickets that the given ticket is blocked by
     */
    @GetMapping
    public ResponseEntity<List<TicketDTO>> getDependencies(@PathVariable String ticketId) {
        return ResponseEntity.ok(
                ticketDependencyService.getDependencies(ticketId)
        );
    }

    /**
     * Removes an existing dependency from a ticket.
     *
     * After removal, the given ticket is no longer blocked by the blocker ticket.
     *
     * @param ticketId id of the blocked ticket
     * @param blockerId id of the ticket that currently blocks it
     * @return 200 OK if the dependency was removed successfully
     */
    @DeleteMapping("/{blockerId}")
    public ResponseEntity<Void> removeDependency(
            @PathVariable String ticketId,
            @PathVariable String blockerId
    ) {
        ticketDependencyService.removeDependency(ticketId, blockerId);
        return ResponseEntity.ok().build();
    }
}