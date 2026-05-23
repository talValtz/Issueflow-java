package com.att.tdp.issueflow;

import com.att.tdp.issueflow.model.entity.Project;
import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.model.enums.Role;
import com.att.tdp.issueflow.repository.ProjectRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProjectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TestDatabaseCleaner databaseCleaner;

    private User owner;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        databaseCleaner.clean();

        owner = new User();
        owner.setUsername("jdoe");
        owner.setEmail("jdoe@example.com");
        owner.setFullName("John Doe");
        owner.setRole(Role.DEVELOPER);
        owner.setPassword(passwordEncoder.encode("secret"));

        owner = userRepository.save(owner);

        token = loginAndGetToken();
    }

    @Test
    void createProject_shouldReturnCreatedProject() throws Exception {
        mockMvc.perform(post("/projects")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sample Project",
                                  "description": "A sample project",
                                  "ownerId": "%s"
                                }
                                """.formatted(owner.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("Sample Project"))
                .andExpect(jsonPath("$.description").value("A sample project"))
                .andExpect(jsonPath("$.ownerId").value(owner.getId()));
    }

    @Test
    void getAllProjects_shouldReturnOnlyNonDeletedProjects() throws Exception {
        createProjectDirectly("Project One", "First project", false);
        createProjectDirectly("Deleted Project", "Should not appear", true);

        mockMvc.perform(get("/projects")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Project One"))
                .andExpect(jsonPath("$[0].description").value("First project"))
                .andExpect(jsonPath("$[0].ownerId").value(owner.getId()));
    }

    @Test
    void getProjectById_shouldReturnProject() throws Exception {
        Project project = createProjectDirectly("Sample Project", "A sample project", false);

        mockMvc.perform(get("/projects/" + project.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(project.getId()))
                .andExpect(jsonPath("$.name").value("Sample Project"))
                .andExpect(jsonPath("$.description").value("A sample project"))
                .andExpect(jsonPath("$.ownerId").value(owner.getId()));
    }

    @Test
    void getProjectById_whenProjectDoesNotExist_shouldReturnNotFound() throws Exception {
        mockMvc.perform(get("/projects/non-existing-id")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateProject_shouldUpdateNameAndDescription() throws Exception {
        Project project = createProjectDirectly("Old Name", "Old description", false);

        mockMvc.perform(patch("/projects/" + project.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Updated Name",
                                  "description": "Updated description"
                                }
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/projects/" + project.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Name"))
                .andExpect(jsonPath("$.description").value("Updated description"));
    }

    @Test
    void deleteProject_shouldSoftDeleteProject() throws Exception {
        Project project = createProjectDirectly("Project To Delete", "Will be soft deleted", false);

        mockMvc.perform(delete("/projects/" + project.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/projects/" + project.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void createProject_withoutToken_shouldReturnUnauthorized() throws Exception {
        mockMvc.perform(post("/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sample Project",
                                  "description": "A sample project",
                                  "ownerId": "%s"
                                }
                                """.formatted(owner.getId())))
                .andExpect(status().isUnauthorized());
    }

    private Project createProjectDirectly(String name, String description, boolean deleted) {
        Project project = new Project();
        project.setName(name);
        project.setDescription(description);
        project.setOwner(owner);
        project.setDeleted(deleted);

        return projectRepository.save(project);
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