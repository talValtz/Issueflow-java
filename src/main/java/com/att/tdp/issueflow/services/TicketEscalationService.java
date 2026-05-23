package com.att.tdp.issueflow.services;

import com.att.tdp.issueflow.model.entity.Ticket;
import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditEntityType;
import com.att.tdp.issueflow.model.enums.TicketPriority;
import com.att.tdp.issueflow.model.enums.TicketStatus;
import com.att.tdp.issueflow.repository.TicketRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class TicketEscalationService {

    private final TicketRepository ticketRepository;
    private final AuditLogService auditLogService;

    public TicketEscalationService(
            TicketRepository ticketRepository,
            AuditLogService auditLogService) {
        this.ticketRepository = ticketRepository;
        this.auditLogService = auditLogService;
    }

    @Scheduled(fixedRateString = "${app.ticket-escalation.fixed-rate-ms:60000}", initialDelayString = "${app.ticket-escalation.initial-delay-ms:60000}")
    @Transactional
    public void escalateOverdueTickets() {
        List<Ticket> overdueTickets = ticketRepository
                .findByDeletedFalseAndDueDateIsNotNullAndDueDateBeforeAndStatusNot(
                        Instant.now(),
                        TicketStatus.DONE);

        for (Ticket ticket : overdueTickets) {
            boolean changed = escalateTicket(ticket);

            if (changed) {
                ticketRepository.save(ticket);

                auditLogService.logSystemAction(
                        AuditAction.AUTO_ESCALATE,
                        AuditEntityType.TICKET,
                        ticket.getId());
            }
        }
    }

    private boolean escalateTicket(Ticket ticket) {
        TicketPriority currentPriority = ticket.getPriority();

        if (currentPriority == TicketPriority.LOW) {
            ticket.setPriority(TicketPriority.MEDIUM);
            ticket.setOverdue(false);
            return true;
        }

        if (currentPriority == TicketPriority.MEDIUM) {
            ticket.setPriority(TicketPriority.HIGH);
            ticket.setOverdue(false);
            return true;
        }

        if (currentPriority == TicketPriority.HIGH) {
            ticket.setPriority(TicketPriority.CRITICAL);
            ticket.setOverdue(true);
            return true;
        }

        if (currentPriority == TicketPriority.CRITICAL && !ticket.isOverdue()) {
            ticket.setOverdue(true);
            return true;
        }

        return false;
    }
}