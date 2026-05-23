package com.att.tdp.issueflow;

import com.att.tdp.issueflow.model.entity.AuditLog;
import com.att.tdp.issueflow.model.entity.Project;
import com.att.tdp.issueflow.model.entity.Ticket;
import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditActor;
import com.att.tdp.issueflow.model.enums.AuditEntityType;
import com.att.tdp.issueflow.model.enums.Role;
import com.att.tdp.issueflow.model.enums.TicketPriority;
import com.att.tdp.issueflow.model.enums.TicketStatus;
import com.att.tdp.issueflow.model.enums.TicketType;
import com.att.tdp.issueflow.repository.AuditLogRepository;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import com.att.tdp.issueflow.services.TicketEscalationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TicketEscalationServiceTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TicketEscalationService ticketEscalationService;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TestDatabaseCleaner databaseCleaner;

    private User developerUser;
    private Project project;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.clean();

        developerUser = createUserDirectly(
                "jdoe",
                "jdoe@example.com",
                "John Doe",
                Role.DEVELOPER,
                "secret"
        );

        project = createProjectDirectly(
                "Escalation Test Project",
                "Project for escalation tests",
                developerUser
        );

        token = loginAndGetToken("jdoe", "secret");
    }

    @Test
    void overdueLowPriorityTicket_shouldEscalateToMedium() {
        Ticket ticket = createTicketDirectly(
                "Low overdue ticket",
                TicketPriority.LOW,
                TicketStatus.TODO,
                Instant.now().minusSeconds(3600),
                false
        );

        ticketEscalationService.escalateOverdueTickets();

        Ticket updatedTicket = ticketRepository.findById(ticket.getId()).orElseThrow();

        assertEquals(TicketPriority.MEDIUM, updatedTicket.getPriority());
        assertFalse(updatedTicket.isOverdue());
        assertEquals(TicketStatus.TODO, updatedTicket.getStatus());
    }

    @Test
    void overdueMediumPriorityTicket_shouldEscalateToHigh() {
        Ticket ticket = createTicketDirectly(
                "Medium overdue ticket",
                TicketPriority.MEDIUM,
                TicketStatus.IN_PROGRESS,
                Instant.now().minusSeconds(3600),
                false
        );

        ticketEscalationService.escalateOverdueTickets();

        Ticket updatedTicket = ticketRepository.findById(ticket.getId()).orElseThrow();

        assertEquals(TicketPriority.HIGH, updatedTicket.getPriority());
        assertFalse(updatedTicket.isOverdue());
        assertEquals(TicketStatus.IN_PROGRESS, updatedTicket.getStatus());
    }

    @Test
    void overdueHighPriorityTicket_shouldEscalateToCriticalAndSetOverdueTrue() {
        Ticket ticket = createTicketDirectly(
                "High overdue ticket",
                TicketPriority.HIGH,
                TicketStatus.IN_REVIEW,
                Instant.now().minusSeconds(3600),
                false
        );

        ticketEscalationService.escalateOverdueTickets();

        Ticket updatedTicket = ticketRepository.findById(ticket.getId()).orElseThrow();

        assertEquals(TicketPriority.CRITICAL, updatedTicket.getPriority());
        assertTrue(updatedTicket.isOverdue());
        assertEquals(TicketStatus.IN_REVIEW, updatedTicket.getStatus());
    }

    @Test
    void overdueCriticalTicket_shouldRemainCriticalAndSetOverdueTrueOnlyOnce() {
        Ticket ticket = createTicketDirectly(
                "Critical overdue ticket",
                TicketPriority.CRITICAL,
                TicketStatus.TODO,
                Instant.now().minusSeconds(3600),
                false
        );

        ticketEscalationService.escalateOverdueTickets();

        Ticket afterFirstRun = ticketRepository.findById(ticket.getId()).orElseThrow();

        assertEquals(TicketPriority.CRITICAL, afterFirstRun.getPriority());
        assertTrue(afterFirstRun.isOverdue());

        long auditCountAfterFirstRun = auditLogRepository.findAll()
                .stream()
                .filter(log -> log.getAction() == AuditAction.AUTO_ESCALATE)
                .filter(log -> log.getEntityType() == AuditEntityType.TICKET)
                .filter(log -> log.getEntityId().equals(ticket.getId()))
                .count();

        ticketEscalationService.escalateOverdueTickets();

        Ticket afterSecondRun = ticketRepository.findById(ticket.getId()).orElseThrow();

        assertEquals(TicketPriority.CRITICAL, afterSecondRun.getPriority());
        assertTrue(afterSecondRun.isOverdue());

        long auditCountAfterSecondRun = auditLogRepository.findAll()
                .stream()
                .filter(log -> log.getAction() == AuditAction.AUTO_ESCALATE)
                .filter(log -> log.getEntityType() == AuditEntityType.TICKET)
                .filter(log -> log.getEntityId().equals(ticket.getId()))
                .count();

        assertEquals(auditCountAfterFirstRun, auditCountAfterSecondRun);
    }

    @Test
    void ticketsWithoutDueDateFutureDueDateDoneStatusOrDeleted_shouldNotEscalate() {
        Ticket noDueDateTicket = createTicketDirectly(
                "No due date ticket",
                TicketPriority.LOW,
                TicketStatus.TODO,
                null,
                false
        );

        Ticket futureDueDateTicket = createTicketDirectly(
                "Future due date ticket",
                TicketPriority.LOW,
                TicketStatus.TODO,
                Instant.now().plusSeconds(3600),
                false
        );

        Ticket doneTicket = createTicketDirectly(
                "Done ticket",
                TicketPriority.LOW,
                TicketStatus.DONE,
                Instant.now().minusSeconds(3600),
                false
        );

        Ticket deletedTicket = createTicketDirectly(
                "Deleted ticket",
                TicketPriority.LOW,
                TicketStatus.TODO,
                Instant.now().minusSeconds(3600),
                true
        );

        ticketEscalationService.escalateOverdueTickets();

        assertEquals(TicketPriority.LOW, ticketRepository.findById(noDueDateTicket.getId()).orElseThrow().getPriority());
        assertEquals(TicketPriority.LOW, ticketRepository.findById(futureDueDateTicket.getId()).orElseThrow().getPriority());
        assertEquals(TicketPriority.LOW, ticketRepository.findById(doneTicket.getId()).orElseThrow().getPriority());
        assertEquals(TicketPriority.LOW, ticketRepository.findById(deletedTicket.getId()).orElseThrow().getPriority());
    }

    @Test
    void escalation_shouldCreateSystemAuditLog() {
        Ticket ticket = createTicketDirectly(
                "Audit escalation ticket",
                TicketPriority.LOW,
                TicketStatus.TODO,
                Instant.now().minusSeconds(3600),
                false
        );

        ticketEscalationService.escalateOverdueTickets();

        List<AuditLog> logs = auditLogRepository.findAll();

        boolean auditLogExists = logs.stream()
                .anyMatch(log ->
                        log.getAction() == AuditAction.AUTO_ESCALATE
                                && log.getEntityType() == AuditEntityType.TICKET
                                && log.getEntityId().equals(ticket.getId())
                                && log.getActor() == AuditActor.SYSTEM
                );

        assertTrue(auditLogExists);
    }

    @Test
    void manualPriorityChange_shouldClearIsOverdueAndNextCycleReEvaluatesFromNewPriority() throws Exception {
        Ticket ticket = createTicketDirectly(
                "Manual priority reset ticket",
                TicketPriority.CRITICAL,
                TicketStatus.TODO,
                Instant.now().minusSeconds(3600),
                false
        );

        ticket.setOverdue(true);
        ticketRepository.save(ticket);

        mockMvc.perform(patch("/tickets/" + ticket.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "priority": "MEDIUM"
                                }
                                """))
                .andExpect(status().isOk());

        Ticket afterManualUpdate = ticketRepository.findById(ticket.getId()).orElseThrow();

        assertEquals(TicketPriority.MEDIUM, afterManualUpdate.getPriority());
        assertFalse(afterManualUpdate.isOverdue());

        ticketEscalationService.escalateOverdueTickets();

        Ticket afterNextEscalation = ticketRepository.findById(ticket.getId()).orElseThrow();

        assertEquals(TicketPriority.HIGH, afterNextEscalation.getPriority());
        assertFalse(afterNextEscalation.isOverdue());
        assertEquals(TicketStatus.TODO, afterNextEscalation.getStatus());
    }

    private User createUserDirectly(
            String username,
            String email,
            String fullName,
            Role role,
            String rawPassword
    ) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(fullName);
        user.setRole(role);
        user.setPassword(passwordEncoder.encode(rawPassword));

        return userRepository.save(user);
    }

    private Project createProjectDirectly(
            String name,
            String description,
            User owner
    ) {
        Project project = new Project();
        project.setName(name);
        project.setDescription(description);
        project.setOwner(owner);
        project.setDeleted(false);

        return projectRepository.save(project);
    }

    private Ticket createTicketDirectly(
            String title,
            TicketPriority priority,
            TicketStatus status,
            Instant dueDate,
            boolean deleted
    ) {
        Ticket ticket = new Ticket();
        ticket.setTitle(title);
        ticket.setDescription("Test description");
        ticket.setStatus(status);
        ticket.setPriority(priority);
        ticket.setType(TicketType.BUG);
        ticket.setProject(project);
        ticket.setAssignee(developerUser);
        ticket.setDueDate(dueDate);
        ticket.setDeleted(deleted);
        ticket.setOverdue(false);

        return ticketRepository.save(ticket);
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        String loginResponse = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "%s"
                                }
                                """.formatted(username, password)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(loginResponse).get("accessToken").asText();
    }
}