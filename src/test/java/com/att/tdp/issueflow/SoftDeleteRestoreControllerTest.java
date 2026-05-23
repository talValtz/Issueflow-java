package com.att.tdp.issueflow;

import com.att.tdp.issueflow.model.entity.Project;
import com.att.tdp.issueflow.model.entity.Ticket;
import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.model.enums.Role;
import com.att.tdp.issueflow.model.enums.TicketPriority;
import com.att.tdp.issueflow.model.enums.TicketStatus;
import com.att.tdp.issueflow.model.enums.TicketType;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SoftDeleteRestoreControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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
    private String adminToken;
    private String developerToken;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.clean();

        createUserDirectly(
                "admin",
                "admin@example.com",
                "Admin User",
                Role.ADMIN,
                "secret");

        developerUser = createUserDirectly(
                "jdoe",
                "jdoe@example.com",
                "John Doe",
                Role.DEVELOPER,
                "secret");

        adminToken = loginAndGetToken("admin", "secret");
        developerToken = loginAndGetToken("jdoe", "secret");
    }

    @Test
    void deletedProjects_shouldBeHiddenFromStandardApiAndVisibleOnlyInDeletedEndpoint() throws Exception {
        Project activeProject = createProjectDirectly(
                "Active Project",
                "This project is active",
                developerUser,
                false);

        Project deletedProject = createProjectDirectly(
                "Deleted Project",
                "This project is soft deleted",
                developerUser,
                true);

        mockMvc.perform(get("/projects")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(activeProject.getId())).exists())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(deletedProject.getId())).doesNotExist());

        mockMvc.perform(get("/projects/deleted")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(deletedProject.getId()))
                .andExpect(jsonPath("$[0].name").value("Deleted Project"));
    }

    @Test
    void restoreProject_shouldRecoverSoftDeletedProject() throws Exception {
        Project deletedProject = createProjectDirectly(
                "Deleted Project",
                "This project should be restored",
                developerUser,
                true);

        mockMvc.perform(get("/projects/" + deletedProject.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/projects/" + deletedProject.getId() + "/restore")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/projects/" + deletedProject.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(deletedProject.getId()))
                .andExpect(jsonPath("$.name").value("Deleted Project"));

        mockMvc.perform(get("/projects/deleted")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(deletedProject.getId())).doesNotExist());
    }

    @Test
    void deletedTickets_shouldBeHiddenFromStandardApiAndVisibleOnlyInDeletedEndpoint() throws Exception {
        Project project = createProjectDirectly(
                "Ticket Project",
                "Project for ticket soft delete",
                developerUser,
                false);

        Ticket activeTicket = createTicketDirectly(
                "Active Ticket",
                TicketStatus.TODO,
                project,
                developerUser,
                false);

        Ticket deletedTicket = createTicketDirectly(
                "Deleted Ticket",
                TicketStatus.TODO,
                project,
                developerUser,
                true);

        mockMvc.perform(get("/tickets")
                .param("projectId", project.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(activeTicket.getId())).exists())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(deletedTicket.getId())).doesNotExist());

        mockMvc.perform(get("/tickets/deleted")
                .param("projectId", project.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(deletedTicket.getId()))
                .andExpect(jsonPath("$[0].title").value("Deleted Ticket"));
    }

    @Test
    void restoreTicket_shouldRecoverSoftDeletedTicket() throws Exception {
        Project project = createProjectDirectly(
                "Ticket Project",
                "Project for restore ticket",
                developerUser,
                false);

        Ticket deletedTicket = createTicketDirectly(
                "Deleted Ticket",
                TicketStatus.TODO,
                project,
                developerUser,
                true);

        mockMvc.perform(get("/tickets/" + deletedTicket.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/tickets/" + deletedTicket.getId() + "/restore")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/tickets/" + deletedTicket.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(deletedTicket.getId()))
                .andExpect(jsonPath("$.title").value("Deleted Ticket"));

        mockMvc.perform(get("/tickets/deleted")
                .param("projectId", project.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(deletedTicket.getId())).doesNotExist());
    }

    @Test
    void adminOnlyEndpoints_withDeveloperToken_shouldReturnForbidden() throws Exception {
        Project deletedProject = createProjectDirectly(
                "Deleted Project",
                "Deleted project",
                developerUser,
                true);

        Project activeProject = createProjectDirectly(
                "Active Project",
                "Active project",
                developerUser,
                false);

        Ticket deletedTicket = createTicketDirectly(
                "Deleted Ticket",
                TicketStatus.TODO,
                activeProject,
                developerUser,
                true);

        mockMvc.perform(get("/projects/deleted")
                .header("Authorization", "Bearer " + developerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/projects/" + deletedProject.getId() + "/restore")
                .header("Authorization", "Bearer " + developerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/tickets/deleted")
                .param("projectId", activeProject.getId())
                .header("Authorization", "Bearer " + developerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/tickets/" + deletedTicket.getId() + "/restore")
                .header("Authorization", "Bearer " + developerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminOnlyEndpoints_withoutToken_shouldReturnUnauthorized() throws Exception {
        Project deletedProject = createProjectDirectly(
                "Deleted Project",
                "Deleted project",
                developerUser,
                true);

        Project activeProject = createProjectDirectly(
                "Active Project",
                "Active project",
                developerUser,
                false);

        Ticket deletedTicket = createTicketDirectly(
                "Deleted Ticket",
                TicketStatus.TODO,
                activeProject,
                developerUser,
                true);

        mockMvc.perform(get("/projects/deleted"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/projects/" + deletedProject.getId() + "/restore"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/tickets/deleted")
                .param("projectId", activeProject.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/tickets/" + deletedTicket.getId() + "/restore"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void restoreTicket_whenProjectIsDeleted_shouldReturnBadRequest() throws Exception {
        Project deletedProject = createProjectDirectly(
                "Deleted Project",
                "Project is deleted",
                developerUser,
                true);

        Ticket deletedTicket = createTicketDirectly(
                "Deleted Ticket",
                TicketStatus.TODO,
                deletedProject,
                developerUser,
                true);

        mockMvc.perform(post("/tickets/" + deletedTicket.getId() + "/restore")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void restoreNonExistingDeletedRecords_shouldReturnNotFound() throws Exception {
        Project activeProject = createProjectDirectly(
                "Active Project",
                "Active project",
                developerUser,
                false);

        mockMvc.perform(post("/projects/not-existing-project-id/restore")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/tickets/not-existing-ticket-id/restore")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/tickets/deleted")
                .param("projectId", "not-existing-project-id")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/tickets/deleted")
                .param("projectId", activeProject.getId())
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void restoreProjectAndTicket_shouldCreateAuditLogs() throws Exception {
        Project deletedProject = createProjectDirectly(
                "Deleted Project",
                "Deleted project",
                developerUser,
                true);

        Project activeProject = createProjectDirectly(
                "Active Project",
                "Active project",
                developerUser,
                false);

        Ticket deletedTicket = createTicketDirectly(
                "Deleted Ticket",
                TicketStatus.TODO,
                activeProject,
                developerUser,
                true);

        mockMvc.perform(post("/projects/" + deletedProject.getId() + "/restore")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(post("/tickets/" + deletedTicket.getId() + "/restore")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        String responseBody = mockMvc.perform(get("/audit-logs")
                .param("action", "RESTORE")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode logs = objectMapper.readTree(responseBody);

        assertHasAuditLog(logs, "RESTORE", "PROJECT", deletedProject.getId());
        assertHasAuditLog(logs, "RESTORE", "TICKET", deletedTicket.getId());
    }

    private void assertHasAuditLog(
            JsonNode logs,
            String expectedAction,
            String expectedEntityType,
            String expectedEntityId) {
        for (JsonNode log : logs) {
            boolean actionMatches = expectedAction.equals(log.get("action").asText());
            boolean entityTypeMatches = expectedEntityType.equals(log.get("entityType").asText());
            boolean entityIdMatches = expectedEntityId.equals(log.get("entityId").asText());

            if (actionMatches && entityTypeMatches && entityIdMatches) {
                return;
            }
        }

        throw new AssertionError(
                "Expected audit log not found: action=" + expectedAction
                        + ", entityType=" + expectedEntityType
                        + ", entityId=" + expectedEntityId);
    }

    private User createUserDirectly(
            String username,
            String email,
            String fullName,
            Role role,
            String rawPassword) {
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
            User owner,
            boolean deleted) {
        Project project = new Project();
        project.setName(name);
        project.setDescription(description);
        project.setOwner(owner);
        project.setDeleted(deleted);

        return projectRepository.save(project);
    }

    private Ticket createTicketDirectly(
            String title,
            TicketStatus status,
            Project project,
            User assignee,
            boolean deleted) {
        Ticket ticket = new Ticket();
        ticket.setTitle(title);
        ticket.setDescription("Test description");
        ticket.setStatus(status);
        ticket.setPriority(TicketPriority.HIGH);
        ticket.setType(TicketType.BUG);
        ticket.setProject(project);
        ticket.setAssignee(assignee);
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