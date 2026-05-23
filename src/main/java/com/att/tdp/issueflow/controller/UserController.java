package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.model.dto.CreateUserDTO;
import com.att.tdp.issueflow.model.dto.MentionsResponseDTO;
import com.att.tdp.issueflow.model.dto.UserDTO;
import com.att.tdp.issueflow.model.dto.UserUpdateDTO;
import com.att.tdp.issueflow.services.CommentMentionService;
import com.att.tdp.issueflow.services.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for user management operations.
 * 
 * Handles user creation, retrieval, updating, and deletion.
 * Also provides access to mentions received by users in comments.
 * 
 * Endpoints:
 * - GET /users - List all users
 * - GET /users/{id} - Get user by ID
 * - GET /users/{userId}/mentions - Get comments where user was @mentioned
 * - POST /users - Create new user
 * - PATCH /users/{id} - Update user information
 * - DELETE /users/{id} - Delete user
 * 
 * @author IssueFlow Team
 * @version 1.0
 */
@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService userService;
    private final CommentMentionService commentMentionService;

    /**
     * Constructs UserController with required services.
     *
     * @param userService the user management service
     * @param commentMentionService the mention tracking service
     */
    public UserController(
            UserService userService,
            CommentMentionService commentMentionService
    ) {
        this.userService = userService;
        this.commentMentionService = commentMentionService;
    }

    /**
     * Retrieves all comments where the specified user was @mentioned.
     *
     * Results are paginated.
     *
     * @param userId the user ID to fetch mentions for
     * @param page the page number (1-indexed), defaults to 1
     * @param pageSize the number of results per page, defaults to 10
     * @return ResponseEntity with MentionsResponseDTO containing:
     *         - data: list of comments mentioning the user
     *         - total: total number of mentions
     *         - page: current page number
     * @throws EntityNotFoundException if user does not exist
     */
    @GetMapping("/{userId}/mentions")
    public ResponseEntity<MentionsResponseDTO> getMentionsForUser(
            @PathVariable String userId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize
    ) {
        return ResponseEntity.ok(
                commentMentionService.getMentionsForUser(userId, page, pageSize)
        );
    }

    /**
     * Retrieves all users in the system.
     *
     * @return ResponseEntity with list of UserDTO objects
     *         (Note: password field is not included)
     */
    @GetMapping
    public ResponseEntity<List<UserDTO>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    /**
     * Retrieves a specific user by ID.
     *
     * @param id the user ID
     * @return ResponseEntity with UserDTO
     *         (Note: password field is not included)
     * @throws EntityNotFoundException if user not found
     */
    @GetMapping("/{id}")
    public ResponseEntity<UserDTO> getUserById(@PathVariable String id) {
        return ResponseEntity.ok(userService.getUserById(id));
    }

    /**
     * Creates a new user.
     *
     * Required fields in request body:
     * - username (unique, required)
     * - email (unique, required)
     * - fullName
     * - role (ADMIN, DEVELOPER, or PROJECT_MANAGER)
     * - password (minimum 8 characters, client-side validation)
     *
     * @param createUserDTO user creation details
     * @return ResponseEntity with created UserDTO (includes user ID)
     *         HTTP 201 Created
     * @throws BadRequestException if validation fails or user already exists
     */
    @PostMapping
    public ResponseEntity<UserDTO> addUser(@Valid @RequestBody CreateUserDTO createUserDTO) {
        return ResponseEntity.ok(userService.addUser(createUserDTO));
    }

    /**
     * Updates an existing user's information.
     *
     * Only the provided fields are updated (partial update).
     * Can update: fullName, role
     *
     * @param id the user ID to update
     * @param updateUserDTO fields to update
     * @return ResponseEntity with updated UserDTO
     * @throws EntityNotFoundException if user not found
     * @throws BadRequestException if validation fails
     */
    @PatchMapping("/{id}")
    public ResponseEntity<UserDTO> updateUser(
            @PathVariable String id,
            @Valid @RequestBody UserUpdateDTO updateUserDTO
    ) {
        return ResponseEntity.ok(userService.updateUser(id, updateUserDTO));
    }

    /**
     * Deletes a user from the system.
     *
     * @param id the user ID to delete
     * @return ResponseEntity with 204 No Content if successful
     *         ResponseEntity with 404 Not Found if user doesn't exist
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable String id) {
        boolean deleted = userService.deleteUser(id);

        if (!deleted) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.noContent().build();
    }
}