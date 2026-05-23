package com.att.tdp.issueflow;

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


import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AutoAssignmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TestDatabaseCleaner databaseCleaner;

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

    private User developerOwner;
    private User secondDeveloper;
    private User thirdDeveloper;
    private User adminUser;
    private Project project;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.clean();

        developerOwner = createUserDirectly(
                "ownerdev",
                "ownerdev@example.com",
                "Owner Developer",
                Role.DEVELOPER,
                "secret"
        );

        secondDeveloper = createUserDirectly(
                "seconddev",
                "seconddev@example.com",
                "Second Developer",
                Role.DEVELOPER,
                "secret"
        );

        thirdDeveloper = createUserDirectly(
                "thirddev",
                "thirddev@example.com",
                "Third Developer",
                Role.DEVELOPER,
                "secret"
        );

        adminUser = createUserDirectly(
                "admin",
                "admin@example.com",
                "Admin User",
                Role.ADMIN,
                "secret"
        );

        project = createProjectDirectly(
                "Auto Assignment Project",
                "Project for auto assignment tests",
                developerOwner
        );

        token = loginAndGetToken("ownerdev", "secret");
    }

    @Test
    void createTicketWithoutAssignee_shouldAutoAssignLeastLoadedDeveloper() throws Exception {
        // Link secondDeveloper to the project with one DONE ticket, so workload is 0.
        createTicketDirectly(
                "Done ticket for second developer",
                TicketStatus.DONE,
                TicketPriority.LOW,
                project,
                secondDeveloper
        );

        // developerOwner has one open ticket, so secondDeveloper should be selected.
        createTicketDirectly(
                "Open ticket for owner",
                TicketStatus.TODO,
                TicketPriority.LOW,
                project,
                developerOwner
        );

        mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Auto assigned ticket",
                                  "description": "Should go to least loaded developer",
                                  "status": "TODO",
                                  "priority": "HIGH",
                                  "type": "BUG",
                                  "projectId": "%s"
                                }
                                """.formatted(project.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(secondDeveloper.getId()));
    }

    @Test
    void createTicketWithoutAssignee_shouldBreakTieByOldestRegistrant() throws Exception {
        // Both developerOwner and secondDeveloper are linked and have 0 open tickets.
        // developerOwner is older because it was created first and is also the project owner.
        createTicketDirectly(
                "Done ticket for second developer",
                TicketStatus.DONE,
                TicketPriority.LOW,
                project,
                secondDeveloper
        );

        mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Tie breaker ticket",
                                  "description": "Should go to oldest developer",
                                  "status": "TODO",
                                  "priority": "MEDIUM",
                                  "type": "FEATURE",
                                  "projectId": "%s"
                                }
                                """.formatted(project.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(developerOwner.getId()));
    }

    @Test
    void createTicketWithoutAssignee_shouldNotAssignAdminUser() throws Exception {
        Project adminOwnedProject = createProjectDirectly(
                "Admin Owned Project",
                "No developer linked to this project",
                adminUser
        );

        String adminToken = loginAndGetToken("admin", "secret");

        mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "No developer candidates",
                                  "description": "Should remain unassigned",
                                  "status": "TODO",
                                  "priority": "LOW",
                                  "type": "TECHNICAL",
                                  "projectId": "%s"
                                }
                                """.formatted(adminOwnedProject.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").doesNotExist());
    }

    @Test
    void createTicketWithExplicitAssignee_shouldNotUseAutoAssignment() throws Exception {
        createTicketDirectly(
                "Open ticket for explicit assignee",
                TicketStatus.TODO,
                TicketPriority.LOW,
                project,
                secondDeveloper
        );

        String responseBody = mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Explicit assignee ticket",
                                  "description": "Should use the provided assignee",
                                  "status": "TODO",
                                  "priority": "HIGH",
                                  "type": "BUG",
                                  "projectId": "%s",
                                  "assigneeId": "%s"
                                }
                                """.formatted(project.getId(), thirdDeveloper.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(thirdDeveloper.getId()))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String ticketId = objectMapper.readTree(responseBody).get("id").asText();

        boolean autoAssignLogExists = auditLogRepository.findAll()
                .stream()
                .anyMatch(log ->
                        log.getAction() == AuditAction.AUTO_ASSIGN
                                && log.getEntityType() == AuditEntityType.TICKET
                                && log.getEntityId().equals(ticketId)
                );

        assertTrue(!autoAssignLogExists);
    }

    @Test
    void patchAssignee_shouldOverrideAssignmentAndShouldNotTriggerAutoAssignment() throws Exception {
        String responseBody = mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Ticket to override",
                                  "description": "Created without explicit assignee",
                                  "status": "TODO",
                                  "priority": "MEDIUM",
                                  "type": "BUG",
                                  "projectId": "%s"
                                }
                                """.formatted(project.getId())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String ticketId = objectMapper.readTree(responseBody).get("id").asText();

        mockMvc.perform(patch("/tickets/" + ticketId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "assigneeId": "%s"
                                }
                                """.formatted(thirdDeveloper.getId())))
                .andExpect(status().isOk());

        mockMvc.perform(get("/tickets/" + ticketId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(thirdDeveloper.getId()));

        long autoAssignLogsForTicket = auditLogRepository.findAll()
                .stream()
                .filter(log -> log.getAction() == AuditAction.AUTO_ASSIGN)
                .filter(log -> log.getEntityType() == AuditEntityType.TICKET)
                .filter(log -> log.getEntityId().equals(ticketId))
                .count();

        // Only the creation may create AUTO_ASSIGN. The PATCH must not create another one.
        assertTrue(autoAssignLogsForTicket <= 1);
    }

    @Test
    void getProjectWorkload_shouldReturnDevelopersSortedByOpenTicketCountAscending() throws Exception {
        createTicketDirectly(
                "Owner open 1",
                TicketStatus.TODO,
                TicketPriority.LOW,
                project,
                developerOwner
        );

        createTicketDirectly(
                "Second done link",
                TicketStatus.DONE,
                TicketPriority.LOW,
                project,
                secondDeveloper
        );

        createTicketDirectly(
                "Third open 1",
                TicketStatus.TODO,
                TicketPriority.LOW,
                project,
                thirdDeveloper
        );

        createTicketDirectly(
                "Third open 2",
                TicketStatus.IN_PROGRESS,
                TicketPriority.LOW,
                project,
                thirdDeveloper
        );

        mockMvc.perform(get("/projects/" + project.getId() + "/workload")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].userId").value(secondDeveloper.getId()))
                .andExpect(jsonPath("$[0].username").value("seconddev"))
                .andExpect(jsonPath("$[0].openTicketCount").value(0))
                .andExpect(jsonPath("$[1].userId").value(developerOwner.getId()))
                .andExpect(jsonPath("$[1].openTicketCount").value(1))
                .andExpect(jsonPath("$[2].userId").value(thirdDeveloper.getId()))
                .andExpect(jsonPath("$[2].openTicketCount").value(2));
    }

    @Test
    void getProjectWorkload_shouldExcludeAdminUsers() throws Exception {
        createTicketDirectly(
                "Admin assigned ticket",
                TicketStatus.TODO,
                TicketPriority.LOW,
                project,
                adminUser
        );

        mockMvc.perform(get("/projects/" + project.getId() + "/workload")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.userId == '%s')]".formatted(adminUser.getId())).doesNotExist());
    }

    @Test
    void getProjectWorkload_forInvalidProject_shouldReturnNotFound() throws Exception {
        mockMvc.perform(get("/projects/not-existing-project-id/workload")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void getProjectWorkload_withoutToken_shouldReturnUnauthorized() throws Exception {
        mockMvc.perform(get("/projects/" + project.getId() + "/workload"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void autoAssignment_shouldCreateSystemAuditLog() throws Exception {
        String responseBody = mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Audit auto assignment ticket",
                                  "description": "Should create AUTO_ASSIGN audit log",
                                  "status": "TODO",
                                  "priority": "HIGH",
                                  "type": "BUG",
                                  "projectId": "%s"
                                }
                                """.formatted(project.getId())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String ticketId = objectMapper.readTree(responseBody).get("id").asText();

        boolean auditLogExists = auditLogRepository.findAll()
                .stream()
                .anyMatch(log ->
                        log.getAction() == AuditAction.AUTO_ASSIGN
                                && log.getEntityType() == AuditEntityType.TICKET
                                && log.getEntityId().equals(ticketId)
                                && log.getActor() == AuditActor.SYSTEM
                );

        assertTrue(auditLogExists);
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
            TicketStatus status,
            TicketPriority priority,
            Project project,
            User assignee
    ) {
        Ticket ticket = new Ticket();
        ticket.setTitle(title);
        ticket.setDescription("Test description");
        ticket.setStatus(status);
        ticket.setPriority(priority);
        ticket.setType(TicketType.BUG);
        ticket.setProject(project);
        ticket.setAssignee(assignee);
        ticket.setDeleted(false);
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