package com.att.tdp.issueflow;

import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.model.enums.Role;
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
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserControllerTest {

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

    private User loggedInUser;
    private String token;

    @BeforeEach
    void setUp() throws Exception {
        ticketRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        loggedInUser = createUserDirectly(
                "jdoe",
                "jdoe@example.com",
                "John Doe",
                Role.DEVELOPER,
                "secret"
        );

        token = loginAndGetToken("jdoe", "secret");
    }

    @Test
    void createUser_shouldReturnCreatedUserWithoutPassword() throws Exception {
        mockMvc.perform(post("/users")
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

                // אסור לחשוף סיסמה, גם לא מוצפנת
                .andExpect(jsonPath("$.password").doesNotExist())

                // לא לחשוף שדות פנימיים
                .andExpect(jsonPath("$.createdAt").doesNotExist())
                .andExpect(jsonPath("$.updatedAt").doesNotExist())
                .andExpect(jsonPath("$.deleted").doesNotExist());
    }

    @Test
    void getAllUsers_shouldReturnUsersWithoutPasswords() throws Exception {
        createUserDirectly(
                "alice",
                "alice@example.com",
                "Alice Smith",
                Role.DEVELOPER,
                "secret"
        );

        mockMvc.perform(get("/users")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())

                // לפחות המשתמש של הלוגין ועוד Alice
                .andExpect(jsonPath("$[0].id").exists())

                // אסור להחזיר password באף משתמש
                .andExpect(jsonPath("$[*].password").doesNotExist())

                // לא להחזיר שדות פנימיים
                .andExpect(jsonPath("$[*].createdAt").doesNotExist())
                .andExpect(jsonPath("$[*].updatedAt").doesNotExist())
                .andExpect(jsonPath("$[*].deleted").doesNotExist());
    }

    @Test
    void getUserById_shouldReturnUserWithoutPassword() throws Exception {
        User user = createUserDirectly(
                "alice",
                "alice@example.com",
                "Alice Smith",
                Role.DEVELOPER,
                "secret"
        );

        mockMvc.perform(get("/users/" + user.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId()))
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.fullName").value("Alice Smith"))
                .andExpect(jsonPath("$.role").value("DEVELOPER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.createdAt").doesNotExist())
                .andExpect(jsonPath("$.updatedAt").doesNotExist())
                .andExpect(jsonPath("$.deleted").doesNotExist());
    }

    @Test
    void getUserById_whenUserDoesNotExist_shouldReturnNotFound() throws Exception {
        mockMvc.perform(get("/users/not-existing-user-id")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateUser_shouldUpdateFullNameAndRoleOnly() throws Exception {
        User user = createUserDirectly(
                "alice",
                "alice@example.com",
                "Alice Smith",
                Role.DEVELOPER,
                "secret"
        );

        mockMvc.perform(patch("/users/" + user.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Alice Updated",
                                  "role": "ADMIN"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId()))
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.fullName").value("Alice Updated"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void updateUser_whenUserDoesNotExist_shouldReturnNotFound() throws Exception {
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
    }

    @Test
    void updateUser_withInvalidRole_shouldReturnBadRequest() throws Exception {
        User user = createUserDirectly(
                "alice",
                "alice@example.com",
                "Alice Smith",
                Role.DEVELOPER,
                "secret"
        );

        mockMvc.perform(patch("/users/" + user.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Alice Updated",
                                  "role": "MANAGER"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createUser_withInvalidRole_shouldReturnBadRequest() throws Exception {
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
    }

    @Test
    void createUser_withMissingUsername_shouldReturnBadRequest() throws Exception {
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
    }

    @Test
    void createUser_withMissingEmail_shouldReturnBadRequest() throws Exception {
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
    void createUser_withDuplicateUsername_shouldReturnError() throws Exception {
        createUserDirectly(
                "alice",
                "alice@example.com",
                "Alice Smith",
                Role.DEVELOPER,
                "secret"
        );

        mockMvc.perform(post("/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "alice",
                                  "email": "alice2@example.com",
                                  "fullName": "Alice Duplicate Username",
                                  "role": "DEVELOPER",
                                  "password": "secret"
                                }
                                """))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void createUser_withDuplicateEmail_shouldReturnError() throws Exception {
        createUserDirectly(
                "alice",
                "alice@example.com",
                "Alice Smith",
                Role.DEVELOPER,
                "secret"
        );

        mockMvc.perform(post("/users")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "alice2",
                                  "email": "alice@example.com",
                                  "fullName": "Alice Duplicate Email",
                                  "role": "DEVELOPER",
                                  "password": "secret"
                                }
                                """))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void deleteUser_shouldRemoveUser() throws Exception {
        User user = createUserDirectly(
                "deleteuser",
                "deleteuser@example.com",
                "Delete User",
                Role.DEVELOPER,
                "secret"
        );

        mockMvc.perform(delete("/users/" + user.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/users/" + user.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteUser_whenUserDoesNotExist_shouldReturnNotFound() throws Exception {
        mockMvc.perform(delete("/users/not-existing-user-id")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void getUsers_withoutToken_shouldReturnUnauthorized() throws Exception {
        mockMvc.perform(get("/users"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createUser_withoutToken_shouldReturnUnauthorizedOrAllowedDependingOnConfig() throws Exception {
        mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "publicuser",
                                  "email": "publicuser@example.com",
                                  "fullName": "Public User",
                                  "role": "DEVELOPER",
                                  "password": "secret"
                                }
                                """))
                .andExpect(status().is2xxSuccessful());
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

        JsonNode jsonNode = objectMapper.readTree(loginResponse);
        return jsonNode.get("accessToken").asText();
    }
}