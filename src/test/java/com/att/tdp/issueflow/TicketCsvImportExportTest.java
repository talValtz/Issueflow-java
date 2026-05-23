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
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TicketCsvImportExportTest {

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
                "secret");

        project = createProjectDirectly(
                "CSV Test Project",
                "Project for CSV tests",
                mainUser);

        token = loginAndGetToken("jdoe", "secret");
    }

    @Test
    void exportTickets_shouldReturnCsvWithExpectedHeadersAndValues() throws Exception {
        Ticket firstTicket = createTicketDirectly(
                "Fix login bug",
                "Normal description",
                TicketStatus.TODO,
                TicketPriority.HIGH,
                TicketType.BUG,
                project,
                mainUser);

        Ticket secondTicket = createTicketDirectly(
                "Title with, comma",
                "Description with \"quotes\" and, comma",
                TicketStatus.IN_PROGRESS,
                TicketPriority.MEDIUM,
                TicketType.FEATURE,
                project,
                null);

        String csv = mockMvc.perform(get("/tickets/export")
                .param("projectId", project.getId())
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("tickets.csv")))
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("text/csv")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        try (CSVParser csvParser = CSVParser.parse(
                new StringReader(csv),
                CSVFormat.DEFAULT.builder()
                        .setHeader()
                        .setSkipHeaderRecord(true)
                        .build())) {
            Map<String, Integer> headers = csvParser.getHeaderMap();

            assertTrue(headers.containsKey("id"));
            assertTrue(headers.containsKey("title"));
            assertTrue(headers.containsKey("description"));
            assertTrue(headers.containsKey("status"));
            assertTrue(headers.containsKey("priority"));
            assertTrue(headers.containsKey("type"));
            assertTrue(headers.containsKey("assigneeId"));

            List<CSVRecord> records = csvParser.getRecords();

            assertEquals(2, records.size());

            CSVRecord firstRecord = records.stream()
                    .filter(record -> record.get("id").equals(firstTicket.getId()))
                    .findFirst()
                    .orElseThrow();

            assertEquals("Fix login bug", firstRecord.get("title"));
            assertEquals("Normal description", firstRecord.get("description"));
            assertEquals("TODO", firstRecord.get("status"));
            assertEquals("HIGH", firstRecord.get("priority"));
            assertEquals("BUG", firstRecord.get("type"));
            assertEquals(mainUser.getId(), firstRecord.get("assigneeId"));

            CSVRecord secondRecord = records.stream()
                    .filter(record -> record.get("id").equals(secondTicket.getId()))
                    .findFirst()
                    .orElseThrow();

            assertEquals("Title with, comma", secondRecord.get("title"));
            assertEquals("Description with \"quotes\" and, comma", secondRecord.get("description"));
            assertEquals("IN_PROGRESS", secondRecord.get("status"));
            assertEquals("MEDIUM", secondRecord.get("priority"));
            assertEquals("FEATURE", secondRecord.get("type"));
        }
    }

    @Test
    void exportTickets_withInvalidProject_shouldReturnNotFound() throws Exception {
        mockMvc.perform(get("/tickets/export")
                .param("projectId", "not-existing-project-id")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void importTickets_shouldCreateTicketsAndReturnSummary() throws Exception {
        String csv = String.join("\n",
                "title,description,status,priority,type,assigneeId",
                "\"Imported ticket\",\"Description with, comma and \"\"quotes\"\"\",TODO,HIGH,BUG," + mainUser.getId(),
                "\"Imported without assignee\",\"No assignee here\",IN_PROGRESS,LOW,TECHNICAL,",
                "\"Invalid status\",\"Should fail\",INVALID_STATUS,HIGH,BUG,",
                "\"Invalid assignee\",\"Should fail\",TODO,HIGH,BUG,not-existing-user-id",
                "");

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "tickets.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/tickets/import")
                .file(file)
                .param("projectId", project.getId())
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(2))
                .andExpect(jsonPath("$.failed").value(2))
                .andExpect(jsonPath("$.errors.length()").value(2));

        mockMvc.perform(get("/tickets")
                .param("projectId", project.getId())
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.title == 'Imported ticket')]").exists())
                .andExpect(jsonPath("$[?(@.title == 'Imported without assignee')]").exists());
    }

    @Test
    void importTickets_shouldHandleCommasAndQuotesCorrectly() throws Exception {
        String csv = """
                title,description,status,priority,type,assigneeId
                "Title with, comma","Description with ""quotes"" and, comma",TODO,HIGH,BUG,%s
                """.formatted(mainUser.getId());

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "tickets.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/tickets/import")
                .file(file)
                .param("projectId", project.getId())
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(1))
                .andExpect(jsonPath("$.failed").value(0))
                .andExpect(jsonPath("$.errors.length()").value(0));

        mockMvc.perform(get("/tickets")
                .param("projectId", project.getId())
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Title with, comma"))
                .andExpect(jsonPath("$[0].description").value("Description with \"quotes\" and, comma"));
    }

    @Test
    void importTickets_withInvalidProject_shouldReturnNotFound() throws Exception {
        String csv = """
                title,description,status,priority,type,assigneeId
                "Ticket","Description",TODO,HIGH,BUG,
                """;

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "tickets.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/tickets/import")
                .file(file)
                .param("projectId", "not-existing-project-id")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void importTickets_withoutFile_shouldReturnBadRequest() throws Exception {
        mockMvc.perform(multipart("/tickets/import")
                .param("projectId", project.getId())
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exportAndImportEndpoints_withoutToken_shouldReturnUnauthorized() throws Exception {
        String csv = """
                title,description,status,priority,type,assigneeId
                "Ticket","Description",TODO,HIGH,BUG,
                """;

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "tickets.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get("/tickets/export")
                .param("projectId", project.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(multipart("/tickets/import")
                .file(file)
                .param("projectId", project.getId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void importTickets_shouldCreateAuditLogsForImportedTickets() throws Exception {
        String csv = """
                title,description,status,priority,type,assigneeId
                "Audit import ticket 1","Description",TODO,HIGH,BUG,
                "Audit import ticket 2","Description",TODO,LOW,FEATURE,
                """;

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "tickets.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/tickets/import")
                .file(file)
                .param("projectId", project.getId())
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(2))
                .andExpect(jsonPath("$.failed").value(0));

        String responseBody = mockMvc.perform(get("/audit-logs")
                .param("entityType", "TICKET")
                .param("action", "IMPORT")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode logs = objectMapper.readTree(responseBody);

        assertEquals(2, logs.size());

        for (JsonNode log : logs) {
            assertEquals("IMPORT", log.get("action").asText());
            assertEquals("TICKET", log.get("entityType").asText());
            assertEquals("USER", log.get("actor").asText());
            assertEquals(mainUser.getId(), log.get("performedBy").asText());
        }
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
            String description,
            TicketStatus status,
            TicketPriority priority,
            TicketType type,
            Project project,
            User assignee) {
        Ticket ticket = new Ticket();
        ticket.setTitle(title);
        ticket.setDescription(description);
        ticket.setStatus(status);
        ticket.setPriority(priority);
        ticket.setType(type);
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