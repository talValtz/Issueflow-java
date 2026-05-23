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

import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TicketDependencyControllerTest {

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
    
    
    private User mainUser;
    private Project project;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.clean();

        mainUser = createUserDirectly(
                "jdoe",
                "jdoe@example.com",
                "John Doe",
                Role.DEVELOPER,
                "secret"
        );

        project = createProjectDirectly(
                "Dependency Test Project",
                "Project for dependency tests",
                mainUser
        );

        token = loginAndGetToken("jdoe", "secret");
    }

    @Test
    void addDependency_shouldCreateDependencyBetweenTicketsInSameProject() throws Exception {
        Ticket blockedTicket = createTicketDirectly("Blocked ticket", TicketStatus.TODO, project, mainUser, false);
        Ticket blockerTicket = createTicketDirectly("Blocker ticket", TicketStatus.TODO, project, mainUser, false);

        mockMvc.perform(post("/tickets/" + blockedTicket.getId() + "/dependencies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "blockedBy": "%s"
                                }
                                """.formatted(blockerTicket.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", not(emptyOrNullString())))
                .andExpect(jsonPath("$.ticketId").value(blockedTicket.getId()))
                .andExpect(jsonPath("$.blockedBy").value(blockerTicket.getId()))
                .andExpect(jsonPath("$.blockedTicket").doesNotExist())
                .andExpect(jsonPath("$.blockerTicket").doesNotExist())
                .andExpect(jsonPath("$.createdAt").doesNotExist());

        mockMvc.perform(get("/tickets/" + blockedTicket.getId() + "/dependencies")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(blockerTicket.getId()))
                .andExpect(jsonPath("$[0].title").value("Blocker ticket"))
                .andExpect(jsonPath("$[0].projectId").value(project.getId()))
                .andExpect(jsonPath("$[0].deleted").doesNotExist())
                .andExpect(jsonPath("$[0].version").doesNotExist());
    }

    @Test
    void addDependency_withMissingBlockedBy_shouldReturnBadRequest() throws Exception {
        Ticket blockedTicket = createTicketDirectly("Blocked ticket", TicketStatus.TODO, project, mainUser, false);

        mockMvc.perform(post("/tickets/" + blockedTicket.getId() + "/dependencies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "blockedBy": ""
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/tickets/" + blockedTicket.getId() + "/dependencies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addDependency_whenTicketsDoNotExist_shouldReturnNotFound() throws Exception {
        Ticket blockerTicket = createTicketDirectly("Blocker ticket", TicketStatus.TODO, project, mainUser, false);

        mockMvc.perform(post("/tickets/not-existing-ticket-id/dependencies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "blockedBy": "%s"
                                }
                                """.formatted(blockerTicket.getId())))
                .andExpect(status().isNotFound());

        Ticket blockedTicket = createTicketDirectly("Blocked ticket", TicketStatus.TODO, project, mainUser, false);

        mockMvc.perform(post("/tickets/" + blockedTicket.getId() + "/dependencies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "blockedBy": "not-existing-blocker-id"
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void addDependency_whenTicketsAreFromDifferentProjects_shouldReturnBadRequest() throws Exception {
        Project secondProject = createProjectDirectly(
                "Second Project",
                "Different project",
                mainUser
        );

        Ticket blockedTicket = createTicketDirectly("Blocked ticket", TicketStatus.TODO, project, mainUser, false);
        Ticket blockerTicket = createTicketDirectly("Blocker from another project", TicketStatus.TODO, secondProject, mainUser, false);

        mockMvc.perform(post("/tickets/" + blockedTicket.getId() + "/dependencies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "blockedBy": "%s"
                                }
                                """.formatted(blockerTicket.getId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addDependency_whenTicketDependsOnItself_shouldReturnBadRequest() throws Exception {
        Ticket ticket = createTicketDirectly("Self dependency ticket", TicketStatus.TODO, project, mainUser, false);

        mockMvc.perform(post("/tickets/" + ticket.getId() + "/dependencies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "blockedBy": "%s"
                                }
                                """.formatted(ticket.getId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addDependency_whenDependencyAlreadyExists_shouldReturnConflict() throws Exception {
        Ticket blockedTicket = createTicketDirectly("Blocked ticket", TicketStatus.TODO, project, mainUser, false);
        Ticket blockerTicket = createTicketDirectly("Blocker ticket", TicketStatus.TODO, project, mainUser, false);

        addDependencyViaApi(blockedTicket.getId(), blockerTicket.getId());

        mockMvc.perform(post("/tickets/" + blockedTicket.getId() + "/dependencies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "blockedBy": "%s"
                                }
                                """.formatted(blockerTicket.getId())))
                .andExpect(status().isConflict());
    }

    @Test
    void removeDependency_shouldDeleteDependencyAndListShouldBecomeEmpty() throws Exception {
        Ticket blockedTicket = createTicketDirectly("Blocked ticket", TicketStatus.TODO, project, mainUser, false);
        Ticket blockerTicket = createTicketDirectly("Blocker ticket", TicketStatus.TODO, project, mainUser, false);

        addDependencyViaApi(blockedTicket.getId(), blockerTicket.getId());

        mockMvc.perform(get("/tickets/" + blockedTicket.getId() + "/dependencies")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(delete("/tickets/" + blockedTicket.getId() + "/dependencies/" + blockerTicket.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/tickets/" + blockedTicket.getId() + "/dependencies")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void removeDependency_whenDependencyDoesNotExist_shouldReturnNotFound() throws Exception {
        Ticket blockedTicket = createTicketDirectly("Blocked ticket", TicketStatus.TODO, project, mainUser, false);
        Ticket blockerTicket = createTicketDirectly("Blocker ticket", TicketStatus.TODO, project, mainUser, false);

        mockMvc.perform(delete("/tickets/" + blockedTicket.getId() + "/dependencies/" + blockerTicket.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void dependencyEndpoints_withoutToken_shouldReturnUnauthorized() throws Exception {
        Ticket blockedTicket = createTicketDirectly("Blocked ticket", TicketStatus.TODO, project, mainUser, false);
        Ticket blockerTicket = createTicketDirectly("Blocker ticket", TicketStatus.TODO, project, mainUser, false);

        mockMvc.perform(get("/tickets/" + blockedTicket.getId() + "/dependencies"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/tickets/" + blockedTicket.getId() + "/dependencies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "blockedBy": "%s"
                                }
                                """.formatted(blockerTicket.getId())))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/tickets/" + blockedTicket.getId() + "/dependencies/" + blockerTicket.getId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void blockedTicket_cannotTransitionToDoneWhenBlockerIsNotDone() throws Exception {
        Ticket blockedTicket = createTicketDirectly("Blocked ticket", TicketStatus.TODO, project, mainUser, false);
        Ticket blockerTicket = createTicketDirectly("Unresolved blocker ticket", TicketStatus.IN_PROGRESS, project, mainUser, false);

        addDependencyViaApi(blockedTicket.getId(), blockerTicket.getId());

        mockMvc.perform(patch("/tickets/" + blockedTicket.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "DONE"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void blockedTicket_canTransitionToDoneWhenAllBlockersAreDone() throws Exception {
        Ticket blockedTicket = createTicketDirectly("Blocked ticket", TicketStatus.TODO, project, mainUser, false);
        Ticket blockerTicket = createTicketDirectly("Resolved blocker ticket", TicketStatus.DONE, project, mainUser, false);

        addDependencyViaApi(blockedTicket.getId(), blockerTicket.getId());

        mockMvc.perform(patch("/tickets/" + blockedTicket.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "DONE"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/tickets/" + blockedTicket.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));
    }

    @Test
    void removingDependency_allowsBlockedTicketToTransitionToDone() throws Exception {
        Ticket blockedTicket = createTicketDirectly("Blocked ticket", TicketStatus.TODO, project, mainUser, false);
        Ticket blockerTicket = createTicketDirectly("Unresolved blocker ticket", TicketStatus.TODO, project, mainUser, false);

        addDependencyViaApi(blockedTicket.getId(), blockerTicket.getId());

        mockMvc.perform(patch("/tickets/" + blockedTicket.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "DONE"
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/tickets/" + blockedTicket.getId() + "/dependencies/" + blockerTicket.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/tickets/" + blockedTicket.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "DONE"
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void addAndRemoveDependency_shouldCreateAuditLogs() throws Exception {
        Ticket blockedTicket = createTicketDirectly("Blocked ticket", TicketStatus.TODO, project, mainUser, false);
        Ticket blockerTicket = createTicketDirectly("Blocker ticket", TicketStatus.TODO, project, mainUser, false);

        String dependencyId = addDependencyViaApi(blockedTicket.getId(), blockerTicket.getId());

        mockMvc.perform(delete("/tickets/" + blockedTicket.getId() + "/dependencies/" + blockerTicket.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        String responseBody = mockMvc.perform(get("/audit-logs?entityType=TICKET_DEPENDENCY")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode logs = objectMapper.readTree(responseBody);

        assertHasAuditLog(logs, "CREATE", "TICKET_DEPENDENCY", dependencyId);
        assertHasAuditLog(logs, "DELETE", "TICKET_DEPENDENCY", dependencyId);
    }

    private String addDependencyViaApi(String blockedTicketId, String blockerTicketId) throws Exception {
        String responseBody = mockMvc.perform(post("/tickets/" + blockedTicketId + "/dependencies")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "blockedBy": "%s"
                                }
                                """.formatted(blockerTicketId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(responseBody).get("id").asText();
    }

    private void assertHasAuditLog(JsonNode logs, String expectedAction, String expectedEntityType, String expectedEntityId) {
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
                        + ", entityId=" + expectedEntityId
        );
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
            Project project,
            User assignee,
            boolean deleted
    ) {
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