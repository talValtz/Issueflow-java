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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.FileSystemUtils;
import java.io.IOException;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AttachmentControllerTest {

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
        private Ticket ticket;
        private String token;

        @BeforeEach
        void setUp() throws Exception {
                databaseCleaner.clean();
                FileSystemUtils.deleteRecursively(Path.of("uploads"));

                mainUser = createUserDirectly(
                                "jdoe",
                                "jdoe@example.com",
                                "John Doe",
                                Role.DEVELOPER,
                                "secret");

                project = createProjectDirectly(
                                "Attachment Test Project",
                                "Project for attachment tests",
                                mainUser);

                ticket = createTicketDirectly(
                                "Ticket with attachment",
                                TicketStatus.TODO,
                                project,
                                mainUser,
                                false);

                token = loginAndGetToken("jdoe", "secret");
        }

        @AfterEach
        void tearDown() throws IOException {
                FileSystemUtils.deleteRecursively(Path.of("uploads"));
        }

        @Test
        void uploadAttachment_withPngFile_shouldCreateAttachment() throws Exception {
                MockMultipartFile file = new MockMultipartFile(
                                "file",
                                "screenshot.png",
                                "image/png",
                                "fake png content".getBytes(StandardCharsets.UTF_8));

                mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                                .file(file)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id", not(emptyOrNullString())))
                                .andExpect(jsonPath("$.ticketId").value(ticket.getId()))
                                .andExpect(jsonPath("$.filename").value("screenshot.png"))
                                .andExpect(jsonPath("$.contentType").value("image/png"))

                                // לא לחשוף שדות פנימיים
                                .andExpect(jsonPath("$.ticket").doesNotExist())
                                .andExpect(jsonPath("$.storagePath").doesNotExist())
                                .andExpect(jsonPath("$.fileSize").doesNotExist())
                                .andExpect(jsonPath("$.deleted").doesNotExist())
                                .andExpect(jsonPath("$.createdAt").doesNotExist());
        }

        @Test
        void uploadAttachment_withAllowedFileTypes_shouldSucceed() throws Exception {
                uploadAllowedFileAndExpectOk("image.jpg", "image/jpeg", "jpeg content");
                uploadAllowedFileAndExpectOk("document.pdf", "application/pdf", "pdf content");
                uploadAllowedFileAndExpectOk("log.txt", "text/plain", "plain text content");
        }

        @Test
        void uploadAttachment_withUnsupportedFileType_shouldReturnBadRequest() throws Exception {
                MockMultipartFile file = new MockMultipartFile(
                                "file",
                                "malware.exe",
                                "application/x-msdownload",
                                "not allowed".getBytes(StandardCharsets.UTF_8));

                mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                                .file(file)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isBadRequest());
        }

        @Test
        void uploadAttachment_withFileLargerThan10Mb_shouldReturnBadRequest() throws Exception {
                byte[] largeContent = new byte[(10 * 1024 * 1024) + 1];

                MockMultipartFile file = new MockMultipartFile(
                                "file",
                                "large.txt",
                                "text/plain",
                                largeContent);

                mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                                .file(file)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isBadRequest());
        }

        @Test
        void uploadAttachment_withoutFile_shouldReturnBadRequest() throws Exception {
                mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isBadRequest());
        }

        @Test
        void uploadAttachment_forNonExistingTicket_shouldReturnNotFound() throws Exception {
                MockMultipartFile file = new MockMultipartFile(
                                "file",
                                "screenshot.png",
                                "image/png",
                                "fake png content".getBytes(StandardCharsets.UTF_8));

                mockMvc.perform(multipart("/tickets/not-existing-ticket-id/attachments")
                                .file(file)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());
        }

        @Test
        void deleteAttachment_shouldSoftDeleteAttachment() throws Exception {
                String attachmentId = uploadAttachmentAndReturnId(
                                "screenshot.png",
                                "image/png",
                                "fake png content");

                mockMvc.perform(delete("/tickets/" + ticket.getId() + "/attachments/" + attachmentId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk());

                mockMvc.perform(delete("/tickets/" + ticket.getId() + "/attachments/" + attachmentId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());
        }

        @Test
        void deleteAttachment_whenAttachmentDoesNotExist_shouldReturnNotFound() throws Exception {
                mockMvc.perform(delete("/tickets/" + ticket.getId() + "/attachments/not-existing-attachment-id")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());
        }

        @Test
        void deleteAttachment_withWrongTicketId_shouldReturnNotFound() throws Exception {
                String attachmentId = uploadAttachmentAndReturnId(
                                "screenshot.png",
                                "image/png",
                                "fake png content");

                Ticket anotherTicket = createTicketDirectly(
                                "Another ticket",
                                TicketStatus.TODO,
                                project,
                                mainUser,
                                false);

                mockMvc.perform(delete("/tickets/" + anotherTicket.getId() + "/attachments/" + attachmentId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isNotFound());
        }

        @Test
        void attachmentEndpoints_withoutToken_shouldReturnUnauthorized() throws Exception {
                MockMultipartFile file = new MockMultipartFile(
                                "file",
                                "screenshot.png",
                                "image/png",
                                "fake png content".getBytes(StandardCharsets.UTF_8));

                mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                                .file(file))
                                .andExpect(status().isUnauthorized());

                mockMvc.perform(delete("/tickets/" + ticket.getId() + "/attachments/some-id"))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void uploadAndDeleteAttachment_shouldCreateAuditLogs() throws Exception {
                String attachmentId = uploadAttachmentAndReturnId(
                                "screenshot.png",
                                "image/png",
                                "fake png content");

                mockMvc.perform(delete("/tickets/" + ticket.getId() + "/attachments/" + attachmentId)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk());

                String responseBody = mockMvc.perform(get("/audit-logs?entityType=ATTACHMENT")
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                JsonNode logs = objectMapper.readTree(responseBody);

                assertHasAuditLog(logs, "CREATE", "ATTACHMENT", attachmentId);
                assertHasAuditLog(logs, "DELETE", "ATTACHMENT", attachmentId);
        }

        private void uploadAllowedFileAndExpectOk(
                        String filename,
                        String contentType,
                        String content) throws Exception {
                MockMultipartFile file = new MockMultipartFile(
                                "file",
                                filename,
                                contentType,
                                content.getBytes(StandardCharsets.UTF_8));

                mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                                .file(file)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id", not(emptyOrNullString())))
                                .andExpect(jsonPath("$.ticketId").value(ticket.getId()))
                                .andExpect(jsonPath("$.filename").value(filename))
                                .andExpect(jsonPath("$.contentType").value(contentType));
        }

        private String uploadAttachmentAndReturnId(
                        String filename,
                        String contentType,
                        String content) throws Exception {
                MockMultipartFile file = new MockMultipartFile(
                                "file",
                                filename,
                                contentType,
                                content.getBytes(StandardCharsets.UTF_8));

                String responseBody = mockMvc.perform(multipart("/tickets/" + ticket.getId() + "/attachments")
                                .file(file)
                                .header("Authorization", "Bearer " + token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").exists())
                                .andReturn()
                                .getResponse()
                                .getContentAsString();

                return objectMapper.readTree(responseBody).get("id").asText();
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