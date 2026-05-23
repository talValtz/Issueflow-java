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
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class IssueFlowApiIntegrationTest {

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
                                "secret");

                token = loginAndGetToken("jdoe", "secret");
        }

        // ------------------------------------------------------------
        // 2.2 Authentication
        // ------------------------------------------------------------

        @Test
        void auth_loginMeAndLogout_shouldWorkCorrectly() throws Exception {
                String loginResponse = mockMvc.perform(post("/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "username": "jdoe",
                                                  "password": "secret"
                                                }
                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.accessToken", not(emptyOrNullString())))
                                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                                .andExpect(jsonPath("$.expiresIn").value(3600))
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                String accessToken = objectMapper.readTree(loginResponse).get("accessToken").asText();

                mockMvc.perform(get("/auth/me")
                                .header("Authorization", "Bearer " + accessToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(mainUser.getId()))
                                .andExpect(jsonPath("$.username").value("jdoe"))
                                .andExpect(jsonPath("$.email").value("jdoe@example.com"))
                                .andExpect(jsonPath("$.fullName").value("John Doe"))
                                .andExpect(jsonPath("$.role").value("DEVELOPER"))
                                .andExpect(jsonPath("$.password").doesNotExist());

                mockMvc.perform(post("/auth/logout")
                                .header("Authorization", "Bearer " + accessToken))
                                .andExpect(status().isOk());

                mockMvc.perform(get("/auth/me")
                                .header("Authorization", "Bearer " + accessToken))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void auth_loginWithWrongPassword_shouldReturnUnauthorized() throws Exception {
                mockMvc.perform(post("/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "username": "jdoe",
                                                  "password": "wrong-password"
                                                }
                                                """))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void auth_meWithoutToken_shouldReturnUnauthorized() throws Exception {
                mockMvc.perform(get("/auth/me"))
                                .andExpect(status().isUnauthorized());
        }

        // ------------------------------------------------------------
        // 2.1 User Management
        // ------------------------------------------------------------

        @Test
        void user_createAndFetch_shouldReturnSafeDtoWithoutPassword() throws Exception {
                String responseBody = mockMvc.perform(post("/users")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "username": "alice",
                                                  "email": "alice@example.com",
                                                  "fullName": "Alice Smith",
                                                  "role": "DEVELOPER",
                                                  "password": "secret"
                                                }
                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id", not(emptyOrNullString())))
                                .andExpect(jsonPath("$.username").value("alice"))
                                .andExpect(jsonPath("$.email").value("alice@example.com"))
                                .andExpect(jsonPath("$.fullName").value("Alice Smith"))
                                .andExpect(jsonPath("$.role").value("DEVELOPER"))
                                .andExpect(jsonPath("$.password").doesNotExist())
                                .andExpect(jsonPath("$.createdAt").doesNotExist())
                                .andExpect(jsonPath("$.updatedAt").doesNotExist())
                                .andExpect(jsonPath("$.deleted").doesNotExist())
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                String aliceId = objectMapper.readTree(responseBody).get("id").asText();

                mockMvc.perform(get("/users/" + aliceId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(aliceId))
                                .andExpect(jsonPath("$.username").value("alice"))
                                .andExpect(jsonPath("$.password").doesNotExist());
        }

        @Test
        void user_getAll_shouldRequireTokenAndHidePasswords() throws Exception {
                createUserDirectly("alice", "alice@example.com", "Alice Smith", Role.DEVELOPER, "secret");

                mockMvc.perform(get("/users"))
                                .andExpect(status().isUnauthorized());

                mockMvc.perform(get("/users")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$[0].id").exists())
                                .andExpect(jsonPath("$[*].password").doesNotExist())
                                .andExpect(jsonPath("$[*].createdAt").doesNotExist())
                                .andExpect(jsonPath("$[*].updatedAt").doesNotExist())
                                .andExpect(jsonPath("$[*].deleted").doesNotExist());
        }

        @Test
        void user_duplicateUsernameAndEmail_shouldReturnConflict() throws Exception {
                createUserDirectly("alice", "alice@example.com", "Alice Smith", Role.DEVELOPER, "secret");

                mockMvc.perform(post("/users")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "username": "alice",
                                                  "email": "alice2@example.com",
                                                  "fullName": "Duplicate Username",
                                                  "role": "DEVELOPER",
                                                  "password": "secret"
                                                }
                                                """))
                                .andExpect(status().isConflict());

                mockMvc.perform(post("/users")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "username": "alice2",
                                                  "email": "alice@example.com",
                                                  "fullName": "Duplicate Email",
                                                  "role": "DEVELOPER",
                                                  "password": "secret"
                                                }
                                                """))
                                .andExpect(status().isConflict());
        }

        @Test
        void user_invalidRoleOrMissingFields_shouldReturnBadRequest() throws Exception {
                mockMvc.perform(post("/users")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "username": "badrole",
                                                  "email": "badrole@example.com",
                                                  "fullName": "Bad Role",
                                                  "role": "MANAGER",
                                                  "password": "secret"
                                                }
                                                """))
                                .andExpect(status().isBadRequest());

                mockMvc.perform(post("/users")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "email": "missingusername@example.com",
                                                  "fullName": "Missing Username",
                                                  "role": "DEVELOPER",
                                                  "password": "secret"
                                                }
                                                """))
                                .andExpect(status().isBadRequest());

                mockMvc.perform(post("/users")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "username": "missingemail",
                                                  "fullName": "Missing Email",
                                                  "role": "DEVELOPER",
                                                  "password": "secret"
                                                }
                                                """))
                                .andExpect(status().isBadRequest());
        }

        @Test
        void user_update_shouldChangeOnlyFullNameAndRole() throws Exception {
                User alice = createUserDirectly("alice", "alice@example.com", "Alice Smith", Role.DEVELOPER, "secret");

                mockMvc.perform(patch("/users/" + alice.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "fullName": "Alice Updated",
                                                  "role": "ADMIN",
                                                  "username": "hacker",
                                                  "email": "hacker@example.com",
                                                  "password": "hacked-password"
                                                }
                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(alice.getId()))
                                .andExpect(jsonPath("$.username").value("alice"))
                                .andExpect(jsonPath("$.email").value("alice@example.com"))
                                .andExpect(jsonPath("$.fullName").value("Alice Updated"))
                                .andExpect(jsonPath("$.role").value("ADMIN"))
                                .andExpect(jsonPath("$.password").doesNotExist());
        }

        @Test
        void user_nonExistingUser_shouldReturnNotFound() throws Exception {
                mockMvc.perform(get("/users/not-existing-user-id")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());

                mockMvc.perform(patch("/users/not-existing-user-id")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "fullName": "Nobody",
                                                  "role": "ADMIN"
                                                }
                                                """))
                                .andExpect(status().isNotFound());

                mockMvc.perform(delete("/users/not-existing-user-id")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());
        }

        @Test
        void user_delete_shouldRemoveUser() throws Exception {
                User userToDelete = createUserDirectly(
                                "deleteuser",
                                "deleteuser@example.com",
                                "Delete User",
                                Role.DEVELOPER,
                                "secret");

                mockMvc.perform(delete("/users/" + userToDelete.getId())
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNoContent());

                mockMvc.perform(get("/users/" + userToDelete.getId())
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());
        }

        // ------------------------------------------------------------
        // 2.3 Project Management
        // ------------------------------------------------------------

        @Test
        void project_createFetchUpdateAndDelete_shouldWorkAndHideInternalFields() throws Exception {
                String createResponse = mockMvc.perform(post("/projects")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "name": "Main Test Project",
                                                  "description": "Project for testing",
                                                  "ownerId": "%s"
                                                }
                                                """.formatted(mainUser.getId())))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id", not(emptyOrNullString())))
                                .andExpect(jsonPath("$.name").value("Main Test Project"))
                                .andExpect(jsonPath("$.description").value("Project for testing"))
                                .andExpect(jsonPath("$.ownerId").value(mainUser.getId()))
                                .andExpect(jsonPath("$.owner").doesNotExist())
                                .andExpect(jsonPath("$.deleted").doesNotExist())
                                .andExpect(jsonPath("$.createdAt").doesNotExist())
                                .andExpect(jsonPath("$.updatedAt").doesNotExist())
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                String projectId = objectMapper.readTree(createResponse).get("id").asText();

                mockMvc.perform(get("/projects/" + projectId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(projectId));

                mockMvc.perform(get("/projects")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$[*].deleted").doesNotExist())
                                .andExpect(jsonPath("$[*].owner").doesNotExist());

                mockMvc.perform(patch("/projects/" + projectId)
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "name": "Updated Main Test Project",
                                                  "description": "Updated project description",
                                                  "ownerId": "not-allowed-owner-id"
                                                }
                                                """))
                                .andExpect(status().isOk());

                mockMvc.perform(get("/projects/" + projectId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.name").value("Updated Main Test Project"))
                                .andExpect(jsonPath("$.description").value("Updated project description"))
                                .andExpect(jsonPath("$.ownerId").value(mainUser.getId()));

                mockMvc.perform(delete("/projects/" + projectId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk());

                mockMvc.perform(get("/projects/" + projectId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());
        }

        @Test
        void project_validationAndSecurityCases_shouldReturnExpectedErrors() throws Exception {
                mockMvc.perform(get("/projects"))
                                .andExpect(status().isUnauthorized());

                mockMvc.perform(post("/projects")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "description": "Missing project name",
                                                  "ownerId": "%s"
                                                }
                                                """.formatted(mainUser.getId())))
                                .andExpect(status().isBadRequest());

                mockMvc.perform(post("/projects")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "name": "Invalid Owner Project",
                                                  "description": "Should fail",
                                                  "ownerId": "not-existing-user-id"
                                                }
                                                """))
                                .andExpect(status().isNotFound());

                mockMvc.perform(get("/projects/not-existing-project-id")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());
        }

        // ------------------------------------------------------------
        // 2.4 Ticket Management
        // ------------------------------------------------------------

        @Test
        void ticket_createFetchUpdateAndDelete_shouldWorkAndHideInternalFields() throws Exception {
                Project project = createProjectDirectly("Main Project", "Test project", mainUser, false);

                String createResponse = mockMvc.perform(post("/tickets")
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
                                                """.formatted(project.getId(), mainUser.getId())))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id", not(emptyOrNullString())))
                                .andExpect(jsonPath("$.title").value("Fix login bug"))
                                .andExpect(jsonPath("$.status").value("TODO"))
                                .andExpect(jsonPath("$.priority").value("HIGH"))
                                .andExpect(jsonPath("$.type").value("BUG"))
                                .andExpect(jsonPath("$.projectId").value(project.getId()))
                                .andExpect(jsonPath("$.assigneeId").value(mainUser.getId()))
                                .andExpect(jsonPath("$.isOverdue").value(false))
                                .andExpect(jsonPath("$.project").doesNotExist())
                                .andExpect(jsonPath("$.assignee").doesNotExist())
                                .andExpect(jsonPath("$.deleted").doesNotExist())
                                .andExpect(jsonPath("$.version").doesNotExist())
                                .andExpect(jsonPath("$.createdAt").doesNotExist())
                                .andExpect(jsonPath("$.updatedAt").doesNotExist())
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                String ticketId = objectMapper.readTree(createResponse).get("id").asText();

                mockMvc.perform(get("/tickets/" + ticketId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(ticketId));

                mockMvc.perform(get("/tickets")
                                .param("projectId", project.getId())
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$[0].projectId").value(project.getId()));

                Project secondProject = createProjectDirectly("Second Project", "Should not be assigned", mainUser,
                                false);

                mockMvc.perform(patch("/tickets/" + ticketId)
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "title": "Fix login bug - updated",
                                                  "description": "Updated ticket description",
                                                  "status": "IN_PROGRESS",
                                                  "priority": "MEDIUM",
                                                  "assigneeId": "%s",
                                                  "type": "FEATURE",
                                                  "projectId": "%s"
                                                }
                                                """.formatted(mainUser.getId(), secondProject.getId())))
                                .andExpect(status().isOk());

                mockMvc.perform(get("/tickets/" + ticketId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.title").value("Fix login bug - updated"))
                                .andExpect(jsonPath("$.description").value("Updated ticket description"))
                                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                                .andExpect(jsonPath("$.priority").value("MEDIUM"))

                                // These fields are not allowed to change in update
                                .andExpect(jsonPath("$.type").value("BUG"))
                                .andExpect(jsonPath("$.projectId").value(project.getId()));

                mockMvc.perform(delete("/tickets/" + ticketId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk());

                mockMvc.perform(get("/tickets/" + ticketId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());
        }

        @Test
        void ticket_optionalAssignee_shouldBeAllowed() throws Exception {
                Project project = createProjectDirectly("Main Project", "Test project", mainUser, false);

                mockMvc.perform(post("/tickets")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "title": "Ticket without assignee",
                                                  "description": "Assignee is optional",
                                                  "status": "TODO",
                                                  "priority": "LOW",
                                                  "type": "TECHNICAL",
                                                  "projectId": "%s"
                                                }
                                                """.formatted(project.getId())))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id", not(emptyOrNullString())))
                                .andExpect(jsonPath("$.assigneeId").exists());
        }

        @Test
        void ticket_validationCases_shouldReturnExpectedErrors() throws Exception {
                Project project = createProjectDirectly("Main Project", "Test project", mainUser, false);

                mockMvc.perform(get("/tickets")
                                .param("projectId", project.getId()))
                                .andExpect(status().isUnauthorized());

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
        void ticket_statusLifecycleRules_shouldBeEnforced() throws Exception {
                Project project = createProjectDirectly("Main Project", "Test project", mainUser, false);
                Ticket ticket = createTicketDirectly("Lifecycle ticket", TicketStatus.TODO, project, mainUser, false);

                mockMvc.perform(patch("/tickets/" + ticket.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "status": "IN_PROGRESS"
                                                }
                                                """))
                                .andExpect(status().isOk());

                mockMvc.perform(patch("/tickets/" + ticket.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "status": "TODO"
                                                }
                                                """))
                                .andExpect(status().isBadRequest());

                mockMvc.perform(patch("/tickets/" + ticket.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "status": "IN_REVIEW"
                                                }
                                                """))
                                .andExpect(status().isOk());

                mockMvc.perform(patch("/tickets/" + ticket.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "status": "DONE"
                                                }
                                                """))
                                .andExpect(status().isOk());

                mockMvc.perform(patch("/tickets/" + ticket.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "title": "Should not update after done"
                                                }
                                                """))
                                .andExpect(status().isBadRequest());
        }

        @Test
        void ticket_softDeletedTicket_shouldNotAppearInProjectTickets() throws Exception {
                Project project = createProjectDirectly("Main Project", "Test project", mainUser, false);
                Ticket activeTicket = createTicketDirectly("Active ticket", TicketStatus.TODO, project, mainUser,
                                false);
                Ticket deletedTicket = createTicketDirectly("Deleted ticket", TicketStatus.TODO, project, mainUser,
                                true);

                mockMvc.perform(get("/tickets")
                                .param("projectId", project.getId())
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(activeTicket.getId())).exists())
                                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(deletedTicket.getId()))
                                                .doesNotExist());
        }

        @Test
        void ticket_simultaneousUpdate_shouldBeBlockedByOptimisticLocking() {
                Project project = createProjectDirectly("Main Project", "Test project", mainUser, false);
                Ticket ticket = createTicketDirectly("Concurrent ticket", TicketStatus.TODO, project, mainUser, false);

                Ticket firstCopy = ticketRepository.findById(ticket.getId()).orElseThrow();
                Ticket secondCopy = ticketRepository.findById(ticket.getId()).orElseThrow();

                firstCopy.setTitle("First update");
                ticketRepository.saveAndFlush(firstCopy);

                secondCopy.setTitle("Second update");

                Exception exception = assertThrows(Exception.class, () -> {
                        ticketRepository.saveAndFlush(secondCopy);
                });

                assertTrue(
                                exception instanceof ObjectOptimisticLockingFailureException
                                                || exception.getCause() instanceof ObjectOptimisticLockingFailureException,
                                "Expected optimistic locking failure when updating a stale ticket copy");
        }

        // ------------------------------------------------------------
        // Helpers
        // ------------------------------------------------------------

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

                JsonNode jsonNode = objectMapper.readTree(loginResponse);
                return jsonNode.get("accessToken").asText();
        }
}