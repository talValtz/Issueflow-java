package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.model.dto.LoginRequestDTO;
import com.att.tdp.issueflow.model.dto.LoginResponseDTO;
import com.att.tdp.issueflow.model.dto.UserDTO;
import com.att.tdp.issueflow.services.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for authentication operations.
 * 
 * Handles user login, logout, and retrieval of current user information.
 * Uses JWT tokens for stateless authentication with token blacklist support.
 * 
 * Endpoints:
 * - POST /auth/login - Authenticate user and obtain JWT token
 * - POST /auth/logout - Logout and blacklist JWT token
 * - GET /auth/me - Get current authenticated user information
 * 
 * @author IssueFlow Team
 * @version 1.0
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    /**
     * Constructs AuthController with required AuthService.
     *
     * @param authService the authentication service instance
     */
    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Authenticates a user with provided credentials and returns a JWT token.
     *
     * The returned token must be included in subsequent requests via the
     * Authorization header with format: "Bearer {token}"
     *
     * @param loginRequestDTO contains username and password
     * @return ResponseEntity with LoginResponseDTO containing:
     *         - accessToken: JWT token (24-hour expiry)
     *         - tokenType: "Bearer"
     *         - expiresIn: token expiration time in seconds
     * @throws IllegalArgumentException if credentials are invalid
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(@RequestBody LoginRequestDTO loginRequestDTO) {
        LoginResponseDTO response = authService.login(loginRequestDTO);
        return ResponseEntity.ok(response);
    }

    /**
     * Logs out the current user by blacklisting their JWT token.
     *
     * After logout, the token cannot be used for subsequent requests and
     * will be rejected with 401 Unauthorized.
     *
     * @param authorizationHeader the JWT token from Authorization header
     * @return ResponseEntity with 200 OK status
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        authService.logout(authorizationHeader);
        return ResponseEntity.ok().build();
    }

    /**
     * Retrieves information about the currently authenticated user.
     *
     * Can only be called with a valid, non-blacklisted JWT token.
     *
     * @param authentication Spring Security principal containing username
     * @return ResponseEntity with UserDTO containing:
     *         - id, username, email, fullName, role
     *         - Does NOT include password
     */
    @GetMapping("/me")
    public ResponseEntity<UserDTO> getCurrentUser(Authentication authentication) {
        UserDTO currentUser = authService.getCurrentUser(authentication.getName());
        return ResponseEntity.ok(currentUser);
    }
}