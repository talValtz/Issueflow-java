package com.att.tdp.issueflow.services;

import com.att.tdp.issueflow.model.dto.CreateTicketDependencyDTO;
import com.att.tdp.issueflow.model.dto.TicketDTO;
import com.att.tdp.issueflow.model.dto.TicketDependencyDTO;
import com.att.tdp.issueflow.model.entity.Ticket;
import com.att.tdp.issueflow.model.entity.TicketDependency;
import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditEntityType;
import com.att.tdp.issueflow.repository.TicketDependencyRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class TicketDependencyService {

    private final TicketDependencyRepository ticketDependencyRepository;
    private final TicketRepository ticketRepository;
    private final AuditLogService auditLogService;

    public TicketDependencyService(
            TicketDependencyRepository ticketDependencyRepository,
            TicketRepository ticketRepository,
            AuditLogService auditLogService
    ) {
        this.ticketDependencyRepository = ticketDependencyRepository;
        this.ticketRepository = ticketRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public TicketDependencyDTO addDependency(
            String ticketId,
            CreateTicketDependencyDTO createTicketDependencyDTO
    ) {
        validateCreateDependencyRequest(createTicketDependencyDTO);

        Ticket blockedTicket = findActiveTicketOrThrow(ticketId);
        Ticket blockerTicket = findActiveTicketOrThrow(createTicketDependencyDTO.getBlockedBy());

        validateDependencyRules(blockedTicket, blockerTicket);

        if (ticketDependencyRepository.existsByBlockedTicketIdAndBlockerTicketId(
                blockedTicket.getId(),
                blockerTicket.getId()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Ticket dependency already exists"
            );
        }

        TicketDependency dependency = new TicketDependency();
        dependency.setBlockedTicket(blockedTicket);
        dependency.setBlockerTicket(blockerTicket);

        TicketDependency savedDependency = ticketDependencyRepository.save(dependency);

        auditLogService.logUserAction(
                AuditAction.CREATE,
                AuditEntityType.TICKET_DEPENDENCY,
                savedDependency.getId()
        );

        return new TicketDependencyDTO(savedDependency);
    }

    @Transactional(readOnly = true)
    public List<TicketDTO> getDependencies(String ticketId) {
        findActiveTicketOrThrow(ticketId);

        return ticketDependencyRepository
                .findByBlockedTicketIdAndBlockerTicketDeletedFalseOrderByCreatedAtAsc(ticketId)
                .stream()
                .map(TicketDependency::getBlockerTicket)
                .map(TicketDTO::new)
                .toList();
    }

    @Transactional
    public void removeDependency(String ticketId, String blockerId) {
        findActiveTicketOrThrow(ticketId);
        findActiveTicketOrThrow(blockerId);

        TicketDependency dependency = ticketDependencyRepository
                .findByBlockedTicketIdAndBlockerTicketId(ticketId, blockerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ticket dependency not found"
                ));

        String dependencyId = dependency.getId();

        ticketDependencyRepository.delete(dependency);

        auditLogService.logUserAction(
                AuditAction.DELETE,
                AuditEntityType.TICKET_DEPENDENCY,
                dependencyId
        );
    }

    private Ticket findActiveTicketOrThrow(String ticketId) {
        return ticketRepository.findByIdAndDeletedFalse(ticketId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ticket not found with id: " + ticketId
                ));
    }

    private void validateCreateDependencyRequest(CreateTicketDependencyDTO createTicketDependencyDTO) {
        if (createTicketDependencyDTO.getBlockedBy() == null ||
                createTicketDependencyDTO.getBlockedBy().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "blockedBy is required"
            );
        }
    }

    private void validateDependencyRules(Ticket blockedTicket, Ticket blockerTicket) {
        if (blockedTicket.getId().equals(blockerTicket.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A ticket cannot depend on itself"
            );
        }

        String blockedTicketProjectId = blockedTicket.getProject().getId();
        String blockerTicketProjectId = blockerTicket.getProject().getId();

        if (!blockedTicketProjectId.equals(blockerTicketProjectId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Both tickets must belong to the same project"
            );
        }
    }
}