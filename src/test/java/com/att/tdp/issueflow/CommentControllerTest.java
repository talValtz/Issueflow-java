package com.att.tdp.issueflow;

import com.att.tdp.issueflow.model.entity.Comment;
import com.att.tdp.issueflow.model.entity.Project;
import com.att.tdp.issueflow.model.entity.Ticket;
import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.model.enums.Role;
import com.att.tdp.issueflow.model.enums.TicketPriority;
import com.att.tdp.issueflow.model.enums.TicketStatus;
import com.att.tdp.issueflow.model.enums.TicketType;
import com.att.tdp.issueflow.repository.CommentRepository;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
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
import com.att.tdp.issueflow.services.CommentMentionService;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.hasSize;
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
class CommentControllerTest {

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
        private CommentRepository commentRepository;

        @Autowired
        private PasswordEncoder passwordEncoder;

        @Autowired
        private TestDatabaseCleaner databaseCleaner;

        @Autowired
        private CommentMentionService commentMentionService;

        private User mainUser;
        private User secondUser;
        private Project project;
        private Ticket ticket;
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

                secondUser = createUserDirectly(
                                "alice",
                                "alice@example.com",
                                "Alice Smith",
                                Role.ADMIN,
                                "secret");

                project = createProjectDirectly("Comment Test Project", "Project for comments", mainUser);
                ticket = createTicketDirectly("Ticket with comments", TicketStatus.TODO, project, mainUser, false);

                token = loginAndGetToken("jdoe", "secret");
        }

        @AfterEach
        void tearDown() {
                commentRepository.deleteAll();
                ticketRepository.deleteAll();
                projectRepository.deleteAll();
                userRepository.deleteAll();
        }

        @Test
        void addComment_shouldCreateCommentWithMentionedUsers() throws Exception {
                mockMvc.perform(post("/tickets/" + ticket.getId() + "/comments")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "authorId": "%s",
                                                  "content": "Hello @jdoe and @alice!"
                                                }
                                                """.formatted(mainUser.getId())))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id", not(emptyOrNullString())))
                                .andExpect(jsonPath("$.ticketId").value(ticket.getId()))
                                .andExpect(jsonPath("$.authorId").value(mainUser.getId()))
                                .andExpect(jsonPath("$.content").value("Hello @jdoe and @alice!"))
                                .andExpect(jsonPath("$.mentionedUsers", hasSize(2)))
                                .andExpect(jsonPath("$.mentionedUsers[*].username",
                                                containsInAnyOrder("jdoe", "alice")))

                                // לא לחשוף אובייקטים פנימיים או שדות פנימיים
                                .andExpect(jsonPath("$.ticket").doesNotExist())
                                .andExpect(jsonPath("$.author").doesNotExist())
                                .andExpect(jsonPath("$.deleted").doesNotExist())
                                .andExpect(jsonPath("$.version").doesNotExist())
                                .andExpect(jsonPath("$.createdAt").doesNotExist())
                                .andExpect(jsonPath("$.updatedAt").doesNotExist());
        }

        @Test
        void getCommentsForTicket_shouldReturnOnlyActiveCommentsForTicket() throws Exception {
                Comment activeComment = createCommentDirectly(ticket, mainUser, "Active comment @jdoe", false);
                Comment deletedComment = createCommentDirectly(ticket, mainUser, "Deleted comment", true);

                mockMvc.perform(get("/tickets/" + ticket.getId() + "/comments")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$", hasSize(1)))
                                .andExpect(jsonPath("$[0].id").value(activeComment.getId()))
                                .andExpect(jsonPath("$[0].id").value(not(deletedComment.getId())))
                                .andExpect(jsonPath("$[0].ticketId").value(ticket.getId()))
                                .andExpect(jsonPath("$[0].authorId").value(mainUser.getId()))
                                .andExpect(jsonPath("$[0].content").value("Active comment @jdoe"))
                                .andExpect(jsonPath("$[0].mentionedUsers", hasSize(1)))
                                .andExpect(jsonPath("$[0].mentionedUsers[0].username").value("jdoe"))
                                .andExpect(jsonPath("$[0].deleted").doesNotExist())
                                .andExpect(jsonPath("$[0].version").doesNotExist());
        }

        @Test
        void updateComment_shouldUpdateOnlyContent() throws Exception {
                Comment comment = createCommentDirectly(ticket, mainUser, "Original content", false);

                Project secondProject = createProjectDirectly("Second Project", "Another project", mainUser);
                Ticket secondTicket = createTicketDirectly("Second ticket", TicketStatus.TODO, secondProject,
                                secondUser, false);

                mockMvc.perform(patch("/tickets/" + ticket.getId() + "/comments/" + comment.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "content": "Updated comment with @alice",
                                                  "authorId": "%s",
                                                  "ticketId": "%s"
                                                }
                                                """.formatted(secondUser.getId(), secondTicket.getId())))
                                .andExpect(status().isOk());

                mockMvc.perform(get("/tickets/" + ticket.getId() + "/comments")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$[0].id").value(comment.getId()))
                                .andExpect(jsonPath("$[0].content").value("Updated comment with @alice"))
                                .andExpect(jsonPath("$[0].authorId").value(mainUser.getId()))
                                .andExpect(jsonPath("$[0].ticketId").value(ticket.getId()))
                                .andExpect(jsonPath("$[0].mentionedUsers", hasSize(1)))
                                .andExpect(jsonPath("$[0].mentionedUsers[0].username").value("alice"));
        }

        @Test
        void deleteComment_shouldSoftDeleteAndHideComment() throws Exception {
                Comment comment = createCommentDirectly(ticket, mainUser, "Comment to delete", false);

                mockMvc.perform(delete("/tickets/" + ticket.getId() + "/comments/" + comment.getId())
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk());

                mockMvc.perform(get("/tickets/" + ticket.getId() + "/comments")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$[?(@.id == '%s')]".formatted(comment.getId())).doesNotExist());

                mockMvc.perform(patch("/tickets/" + ticket.getId() + "/comments/" + comment.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "content": "Should not update deleted comment"
                                                }
                                                """))
                                .andExpect(status().isNotFound());

                mockMvc.perform(delete("/tickets/" + ticket.getId() + "/comments/" + comment.getId())
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());
        }

        @Test
        void commentEndpoints_withoutToken_shouldReturnUnauthorized() throws Exception {
                Comment comment = createCommentDirectly(ticket, mainUser, "Comment", false);

                mockMvc.perform(get("/tickets/" + ticket.getId() + "/comments"))
                                .andExpect(status().isUnauthorized());

                mockMvc.perform(post("/tickets/" + ticket.getId() + "/comments")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "authorId": "%s",
                                                  "content": "Unauthorized comment"
                                                }
                                                """.formatted(mainUser.getId())))
                                .andExpect(status().isUnauthorized());

                mockMvc.perform(patch("/tickets/" + ticket.getId() + "/comments/" + comment.getId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "content": "Unauthorized update"
                                                }
                                                """))
                                .andExpect(status().isUnauthorized());

                mockMvc.perform(delete("/tickets/" + ticket.getId() + "/comments/" + comment.getId()))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void addComment_withInvalidInput_shouldReturnExpectedErrors() throws Exception {
                mockMvc.perform(post("/tickets/not-existing-ticket-id/comments")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "authorId": "%s",
                                                  "content": "Comment on missing ticket"
                                                }
                                                """.formatted(mainUser.getId())))
                                .andExpect(status().isNotFound());

                mockMvc.perform(post("/tickets/" + ticket.getId() + "/comments")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "authorId": "not-existing-user-id",
                                                  "content": "Invalid author"
                                                }
                                                """))
                                .andExpect(status().isNotFound());

                mockMvc.perform(post("/tickets/" + ticket.getId() + "/comments")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "authorId": "%s",
                                                  "content": ""
                                                }
                                                """.formatted(mainUser.getId())))
                                .andExpect(status().isBadRequest());

                mockMvc.perform(post("/tickets/" + ticket.getId() + "/comments")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "content": "Missing author"
                                                }
                                                """))
                                .andExpect(status().isBadRequest());

                mockMvc.perform(post("/tickets/" + ticket.getId() + "/comments")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "authorId": "%s"
                                                }
                                                """.formatted(mainUser.getId())))
                                .andExpect(status().isBadRequest());
        }

        @Test
        void updateComment_withInvalidInput_shouldReturnExpectedErrors() throws Exception {
                Comment comment = createCommentDirectly(ticket, mainUser, "Original comment", false);

                Project anotherProject = createProjectDirectly("Another Project", "Another project", mainUser);
                Ticket anotherTicket = createTicketDirectly("Another ticket", TicketStatus.TODO, anotherProject,
                                mainUser, false);

                mockMvc.perform(patch("/tickets/" + ticket.getId() + "/comments/not-existing-comment-id")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "content": "Update missing comment"
                                                }
                                                """))
                                .andExpect(status().isNotFound());

                mockMvc.perform(patch("/tickets/" + anotherTicket.getId() + "/comments/" + comment.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "content": "Wrong ticket id"
                                                }
                                                """))
                                .andExpect(status().isNotFound());

                mockMvc.perform(patch("/tickets/" + ticket.getId() + "/comments/" + comment.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "content": ""
                                                }
                                                """))
                                .andExpect(status().isBadRequest());

                mockMvc.perform(patch("/tickets/not-existing-ticket-id/comments/" + comment.getId())
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "content": "Ticket does not exist"
                                                }
                                                """))
                                .andExpect(status().isNotFound());
        }

        @Test
        void deleteComment_withWrongTicketOrMissingComment_shouldReturnNotFound() throws Exception {
                Comment comment = createCommentDirectly(ticket, mainUser, "Comment", false);

                Project anotherProject = createProjectDirectly("Another Project", "Another project", mainUser);
                Ticket anotherTicket = createTicketDirectly("Another ticket", TicketStatus.TODO, anotherProject,
                                mainUser, false);

                mockMvc.perform(delete("/tickets/" + anotherTicket.getId() + "/comments/" + comment.getId())
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());

                mockMvc.perform(delete("/tickets/" + ticket.getId() + "/comments/not-existing-comment-id")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());

                mockMvc.perform(delete("/tickets/not-existing-ticket-id/comments/" + comment.getId())
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());
        }

        @Test
        void commentMentions_shouldIgnoreUnknownUsersAndAvoidDuplicates() throws Exception {
                mockMvc.perform(post("/tickets/" + ticket.getId() + "/comments")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "authorId": "%s",
                                                  "content": "Hello @jdoe @jdoe @unknown @alice!"
                                                }
                                                """.formatted(mainUser.getId())))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.mentionedUsers", hasSize(2)))
                                .andExpect(jsonPath("$.mentionedUsers[*].username",
                                                containsInAnyOrder("jdoe", "alice")));
        }

        @Test
        void comment_simultaneousUpdate_shouldBeBlockedByOptimisticLocking() {
                Comment comment = createCommentDirectly(ticket, mainUser, "Concurrent comment", false);

                Comment firstCopy = commentRepository.findById(comment.getId()).orElseThrow();
                Comment secondCopy = commentRepository.findById(comment.getId()).orElseThrow();

                firstCopy.setContent("First update");
                commentRepository.saveAndFlush(firstCopy);

                secondCopy.setContent("Second update");

                Exception exception = assertThrows(Exception.class, () -> {
                        commentRepository.saveAndFlush(secondCopy);
                });

                assertTrue(
                                exception instanceof ObjectOptimisticLockingFailureException
                                                || exception.getCause() instanceof ObjectOptimisticLockingFailureException,
                                "Expected optimistic locking failure when updating a stale comment copy");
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
                        User owner) {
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

        private Comment createCommentDirectly(
                        Ticket ticket,
                        User author,
                        String content,
                        boolean deleted) {
                Comment comment = new Comment();
                comment.setTicket(ticket);
                comment.setAuthor(author);
                comment.setContent(content);
                comment.setDeleted(deleted);

                Comment savedComment = commentRepository.save(comment);

                if (!deleted) {
                        commentMentionService.syncMentions(savedComment);
                }

                return savedComment;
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