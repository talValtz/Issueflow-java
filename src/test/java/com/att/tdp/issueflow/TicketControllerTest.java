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
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TicketControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TicketRepository ticketRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TestDatabaseCleaner databaseCleaner;

    private User user;
    private Project project;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.clean();

        user = new User();
        user.setUsername("jdoe");
        user.setEmail("jdoe@example.com");
        user.setFullName("John Doe");
        user.setRole(Role.DEVELOPER);
        user.setPassword(passwordEncoder.encode("secret"));
        user = userRepository.save(user);

        project = new Project();
        project.setName("Ticket Test Project");
        project.setDescription("Project for testing ticket APIs");
        project.setOwner(user);
        project.setDeleted(false);
        project = projectRepository.save(project);

        token = loginAndGetToken();
    }

    @Test
    void createTicket_shouldReturnCreatedTicket_withoutInternalFields() throws Exception {
        mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Fix login bug",
                                  "description": "Login fails for invalid token handling",
                                  "status": "TODO",
                                  "priority": "HIGH",
                                  "type": "BUG",
                                  "projectId": "%s",
                                  "assigneeId": "%s",
                                  "dueDate": "2026-04-01T00:00:00Z"
                                }
                                """.formatted(project.getId(), user.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", not(emptyOrNullString())))
                .andExpect(jsonPath("$.title").value("Fix login bug"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.type").value("BUG"))
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.assigneeId").value(user.getId()))
                .andExpect(jsonPath("$.isOverdue").value(false))

                // שדות שלא אמורים להיחשף
                .andExpect(jsonPath("$.deleted").doesNotExist())
                .andExpect(jsonPath("$.version").doesNotExist())
                .andExpect(jsonPath("$.createdAt").doesNotExist())
                .andExpect(jsonPath("$.updatedAt").doesNotExist())
                .andExpect(jsonPath("$.project").doesNotExist())
                .andExpect(jsonPath("$.assignee").doesNotExist());
    }

    @Test
    void getTicketById_shouldReturnTicket() throws Exception {
        Ticket ticket = createTicketDirectly("Fix login bug", TicketStatus.TODO, false);

        mockMvc.perform(get("/tickets/" + ticket.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ticket.getId()))
                .andExpect(jsonPath("$.title").value("Fix login bug"))
                .andExpect(jsonPath("$.projectId").value(project.getId()))
                .andExpect(jsonPath("$.deleted").doesNotExist())
                .andExpect(jsonPath("$.version").doesNotExist());
    }

    @Test
    void getTicketsByProject_shouldReturnOnlyProjectTicketsAndHideDeleted() throws Exception {
        Ticket activeTicket = createTicketDirectly("Active ticket", TicketStatus.TODO, false);
        Ticket deletedTicket = createTicketDirectly("Deleted ticket", TicketStatus.TODO, true);

        mockMvc.perform(get("/tickets")
                        .param("projectId", project.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(activeTicket.getId()))
                .andExpect(jsonPath("$[0].id").value(not(deletedTicket.getId())))
                .andExpect(jsonPath("$[0].projectId").value(project.getId()))
                .andExpect(jsonPath("$[0].deleted").doesNotExist())
                .andExpect(jsonPath("$[0].version").doesNotExist());
    }

    @Test
    void createTicket_withoutToken_shouldReturnUnauthorized() throws Exception {
        mockMvc.perform(post("/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Unauthorized ticket",
                                  "description": "Should fail",
                                  "status": "TODO",
                                  "priority": "HIGH",
                                  "type": "BUG",
                                  "projectId": "%s"
                                }
                                """.formatted(project.getId())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createTicket_withoutTitle_shouldReturnBadRequest() throws Exception {
        mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Missing title",
                                  "status": "TODO",
                                  "priority": "HIGH",
                                  "type": "BUG",
                                  "projectId": "%s"
                                }
                                """.formatted(project.getId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTicket_withInvalidStatus_shouldReturnBadRequest() throws Exception {
        mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Invalid status ticket",
                                  "description": "Should fail",
                                  "status": "INVALID_STATUS",
                                  "priority": "HIGH",
                                  "type": "BUG",
                                  "projectId": "%s"
                                }
                                """.formatted(project.getId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTicket_withInvalidPriority_shouldReturnBadRequest() throws Exception {
        mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Invalid priority ticket",
                                  "description": "Should fail",
                                  "status": "TODO",
                                  "priority": "SUPER_HIGH",
                                  "type": "BUG",
                                  "projectId": "%s"
                                }
                                """.formatted(project.getId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTicket_withInvalidType_shouldReturnBadRequest() throws Exception {
        mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Invalid type ticket",
                                  "description": "Should fail",
                                  "status": "TODO",
                                  "priority": "HIGH",
                                  "type": "TASK",
                                  "projectId": "%s"
                                }
                                """.formatted(project.getId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTicket_withInvalidProjectId_shouldReturnNotFound() throws Exception {
        mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Invalid project ticket",
                                  "description": "Should fail",
                                  "status": "TODO",
                                  "priority": "HIGH",
                                  "type": "BUG",
                                  "projectId": "not-existing-project-id"
                                }
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void createTicket_withInvalidAssigneeId_shouldReturnNotFound() throws Exception {
        mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Invalid assignee ticket",
                                  "description": "Should fail",
                                  "status": "TODO",
                                  "priority": "HIGH",
                                  "type": "BUG",
                                  "projectId": "%s",
                                  "assigneeId": "not-existing-user-id"
                                }
                                """.formatted(project.getId())))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateTicket_forwardStatusTransition_shouldReturnOk() throws Exception {
        Ticket ticket = createTicketDirectly("Ticket to update", TicketStatus.TODO, false);

        mockMvc.perform(patch("/tickets/" + ticket.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "IN_PROGRESS",
                                  "priority": "MEDIUM"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/tickets/" + ticket.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"));
    }

    @Test
    void updateTicket_backwardStatusTransition_shouldReturnBadRequest() throws Exception {
        Ticket ticket = createTicketDirectly("Ticket in progress", TicketStatus.IN_PROGRESS, false);

        mockMvc.perform(patch("/tickets/" + ticket.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "TODO"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateTicket_whenTicketIsDone_shouldReturnBadRequest() throws Exception {
        Ticket ticket = createTicketDirectly("Done ticket", TicketStatus.DONE, false);

        mockMvc.perform(patch("/tickets/" + ticket.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Should not update"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deleteTicket_shouldSoftDeleteTicketAndHideIt() throws Exception {
        Ticket ticket = createTicketDirectly("Ticket to delete", TicketStatus.TODO, false);

        mockMvc.perform(delete("/tickets/" + ticket.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/tickets/" + ticket.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/tickets")
                        .param("projectId", project.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(ticket.getId())).doesNotExist());
    }

    private Ticket createTicketDirectly(String title, TicketStatus status, boolean deleted) {
        Ticket ticket = new Ticket();
        ticket.setTitle(title);
        ticket.setDescription("Test description");
        ticket.setStatus(status);
        ticket.setPriority(TicketPriority.HIGH);
        ticket.setType(TicketType.BUG);
        ticket.setProject(project);
        ticket.setAssignee(user);
        ticket.setDeleted(deleted);
        ticket.setOverdue(false);

        return ticketRepository.save(ticket);
    }

    private String loginAndGetToken() throws Exception {
        String loginResponse = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "jdoe",
                                  "password": "secret"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode jsonNode = objectMapper.readTree(loginResponse);
        return jsonNode.get("accessToken").asText();
    }
}