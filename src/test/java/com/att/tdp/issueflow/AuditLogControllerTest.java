package com.att.tdp.issueflow;

import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.model.enums.Role;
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

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuditLogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TestDatabaseCleaner databaseCleaner;

    private User mainUser;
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

        token = loginAndGetToken("jdoe", "secret");
    }

    @Test
    void auditLogs_shouldBeCreatedForProjectTicketAndCommentActions() throws Exception {
        String projectId = createProjectViaApi();
        updateProjectViaApi(projectId);

        String ticketId = createTicketViaApi(projectId);
        updateTicketViaApi(ticketId);

        String commentId = createCommentViaApi(ticketId);
        updateCommentViaApi(ticketId, commentId);
        deleteCommentViaApi(ticketId, commentId);

        deleteTicketViaApi(ticketId);
        deleteProjectViaApi(projectId);

        JsonNode logs = getAuditLogs("");

        assertHasLog(logs, "CREATE", "PROJECT", projectId, mainUser.getId(), "USER");
        assertHasLog(logs, "UPDATE", "PROJECT", projectId, mainUser.getId(), "USER");
        assertHasLog(logs, "DELETE", "PROJECT", projectId, mainUser.getId(), "USER");

        assertHasLog(logs, "CREATE", "TICKET", ticketId, mainUser.getId(), "USER");
        assertHasLog(logs, "UPDATE", "TICKET", ticketId, mainUser.getId(), "USER");
        assertHasLog(logs, "DELETE", "TICKET", ticketId, mainUser.getId(), "USER");

        assertHasLog(logs, "CREATE", "COMMENT", commentId, mainUser.getId(), "USER");
        assertHasLog(logs, "UPDATE", "COMMENT", commentId, mainUser.getId(), "USER");
        assertHasLog(logs, "DELETE", "COMMENT", commentId, mainUser.getId(), "USER");
    }

    @Test
    void auditLogs_shouldSupportFilteringByEntityTypeEntityIdActionAndActor() throws Exception {
        String projectId = createProjectViaApi();
        String ticketId = createTicketViaApi(projectId);

        updateTicketViaApi(ticketId);
        deleteTicketViaApi(ticketId);

        JsonNode ticketLogs = getAuditLogs("?entityType=TICKET");

        assertEveryLogHas(ticketLogs, "entityType", "TICKET");
        assertHasLog(ticketLogs, "CREATE", "TICKET", ticketId, mainUser.getId(), "USER");
        assertHasLog(ticketLogs, "UPDATE", "TICKET", ticketId, mainUser.getId(), "USER");
        assertHasLog(ticketLogs, "DELETE", "TICKET", ticketId, mainUser.getId(), "USER");

        JsonNode specificEntityLogs = getAuditLogs("?entityId=" + ticketId);

        assertEveryLogHas(specificEntityLogs, "entityId", ticketId);
        assertHasActions(specificEntityLogs, Set.of("CREATE", "UPDATE", "DELETE"));

        JsonNode updateLogs = getAuditLogs("?action=UPDATE");

        assertEveryLogHas(updateLogs, "action", "UPDATE");
        assertHasLog(updateLogs, "UPDATE", "TICKET", ticketId, mainUser.getId(), "USER");

        JsonNode userActorLogs = getAuditLogs("?actor=USER");

        assertEveryLogHas(userActorLogs, "actor", "USER");
        assertHasLog(userActorLogs, "CREATE", "TICKET", ticketId, mainUser.getId(), "USER");
    }

    @Test
    void auditLogs_shouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/audit-logs"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void logout_shouldCreateAuditLog() throws Exception {
        mockMvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        String newToken = loginAndGetToken("jdoe", "secret");

        String responseBody = mockMvc.perform(get("/audit-logs?entityType=AUTH&action=LOGOUT")
                        .header("Authorization", "Bearer " + newToken))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode logs = objectMapper.readTree(responseBody);

        assertHasLog(logs, "LOGOUT", "AUTH", null, mainUser.getId(), "USER");
    }

    private String createProjectViaApi() throws Exception {
        String responseBody = mockMvc.perform(post("/projects")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Audit Test Project",
                                  "description": "Project for audit testing",
                                  "ownerId": "%s"
                                }
                                """.formatted(mainUser.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(responseBody).get("id").asText();
    }

    private void updateProjectViaApi(String projectId) throws Exception {
        mockMvc.perform(patch("/projects/" + projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Updated Audit Test Project",
                                  "description": "Updated audit project"
                                }
                                """))
                .andExpect(status().isOk());
    }

    private void deleteProjectViaApi(String projectId) throws Exception {
        mockMvc.perform(delete("/projects/" + projectId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    private String createTicketViaApi(String projectId) throws Exception {
        String responseBody = mockMvc.perform(post("/tickets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Audit ticket",
                                  "description": "Ticket for audit testing",
                                  "status": "TODO",
                                  "priority": "HIGH",
                                  "type": "BUG",
                                  "projectId": "%s",
                                  "assigneeId": "%s"
                                }
                                """.formatted(projectId, mainUser.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(responseBody).get("id").asText();
    }

    private void updateTicketViaApi(String ticketId) throws Exception {
        mockMvc.perform(patch("/tickets/" + ticketId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Updated audit ticket",
                                  "status": "IN_PROGRESS",
                                  "priority": "MEDIUM"
                                }
                                """))
                .andExpect(status().isOk());
    }

    private void deleteTicketViaApi(String ticketId) throws Exception {
        mockMvc.perform(delete("/tickets/" + ticketId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    private String createCommentViaApi(String ticketId) throws Exception {
        String responseBody = mockMvc.perform(post("/tickets/" + ticketId + "/comments")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "authorId": "%s",
                                  "content": "Audit comment for @jdoe"
                                }
                                """.formatted(mainUser.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(responseBody).get("id").asText();
    }

    private void updateCommentViaApi(String ticketId, String commentId) throws Exception {
        mockMvc.perform(patch("/tickets/" + ticketId + "/comments/" + commentId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "content": "Updated audit comment"
                                }
                                """))
                .andExpect(status().isOk());
    }

    private void deleteCommentViaApi(String ticketId, String commentId) throws Exception {
        mockMvc.perform(delete("/tickets/" + ticketId + "/comments/" + commentId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    private JsonNode getAuditLogs(String queryString) throws Exception {
        String responseBody = mockMvc.perform(get("/audit-logs" + queryString)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(responseBody);
    }

    private void assertHasLog(
            JsonNode logs,
            String expectedAction,
            String expectedEntityType,
            String expectedEntityId,
            String expectedPerformedBy,
            String expectedActor
    ) {
        for (JsonNode log : logs) {
            boolean actionMatches = expectedAction.equals(log.get("action").asText());
            boolean entityTypeMatches = expectedEntityType.equals(log.get("entityType").asText());
            boolean actorMatches = expectedActor.equals(log.get("actor").asText());

            boolean entityIdMatches;
            if (expectedEntityId == null) {
                entityIdMatches = log.get("entityId") == null || log.get("entityId").isNull();
            } else {
                entityIdMatches = expectedEntityId.equals(log.get("entityId").asText());
            }

            boolean performedByMatches;
            if (expectedPerformedBy == null) {
                performedByMatches = log.get("performedBy") == null || log.get("performedBy").isNull();
            } else {
                performedByMatches = expectedPerformedBy.equals(log.get("performedBy").asText());
            }

            if (actionMatches && entityTypeMatches && entityIdMatches && performedByMatches && actorMatches) {
                return;
            }
        }

        throw new AssertionError(
                "Expected audit log was not found: action=" + expectedAction
                        + ", entityType=" + expectedEntityType
                        + ", entityId=" + expectedEntityId
                        + ", performedBy=" + expectedPerformedBy
                        + ", actor=" + expectedActor
        );
    }

    private void assertEveryLogHas(JsonNode logs, String fieldName, String expectedValue) {
        assertTrue(logs.isArray(), "Audit logs response should be an array");
        assertTrue(logs.size() > 0, "Expected at least one audit log");

        for (JsonNode log : logs) {
            assertEquals(
                    expectedValue,
                    log.get(fieldName).asText(),
                    "Unexpected audit log field value for " + fieldName
            );
        }
    }

    private void assertHasActions(JsonNode logs, Set<String> expectedActions) {
        Set<String> actualActions = new HashSet<>();

        for (JsonNode log : logs) {
            actualActions.add(log.get("action").asText());
        }

        assertTrue(
                actualActions.containsAll(expectedActions),
                "Expected actions " + expectedActions + " but got " + actualActions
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