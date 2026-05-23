package com.att.tdp.issueflow.services;

import com.att.tdp.issueflow.model.dto.LoginRequestDTO;
import com.att.tdp.issueflow.model.dto.LoginResponseDTO;
import com.att.tdp.issueflow.model.dto.UserDTO;
import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.repository.UserRepository;
import com.att.tdp.issueflow.security.JwtService;
import com.att.tdp.issueflow.security.TokenBlacklistService;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditActor;
import com.att.tdp.issueflow.model.enums.AuditEntityType;

/**
 * Service responsible for user authentication and session control.
 *
 * Responsibilities include:
 * - authenticating users with username/password credentials
 * - generating JWT tokens for successful logins
 * - blacklisting JWT tokens on logout
 * - retrieving the currently authenticated user
 * - recording authentication events in the audit log
 *
 * This service is a core part of the authentication flow and ties
 * Spring Security authentication to application-level user management.
 */
@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final TokenBlacklistService tokenBlacklistService;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    public AuthService(
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            TokenBlacklistService tokenBlacklistService,
            UserRepository userRepository,
            AuditLogService auditLogService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.tokenBlacklistService = tokenBlacklistService;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }

    public LoginResponseDTO login(LoginRequestDTO loginRequestDTO) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        loginRequestDTO.getUsername(),
                        loginRequestDTO.getPassword()));

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        String token = jwtService.generateToken(userDetails);

        return new LoginResponseDTO(
                token,
                "Bearer",
                jwtService.getExpirationSeconds());
    }

    public void logout(String authorizationHeader) {
        String token = extractTokenFromHeader(authorizationHeader);
        String performedBy = null;

        try {
            String username = jwtService.extractUsername(token);

            performedBy = userRepository.findByUsername(username)
                    .map(User::getId)
                    .orElse(null);
        } catch (Exception ignored) {
            // If the token cannot be parsed, logout will still fail/continue according to
            // existing flow.
            // The audit log will be written without performedBy only if username extraction
            // failed.
        }

        tokenBlacklistService.blacklist(token);

        auditLogService.log(
                AuditAction.LOGOUT,
                AuditEntityType.AUTH,
                null,
                performedBy,
                AuditActor.USER);
    }

    public UserDTO getCurrentUser(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Current user not found"));

        return new UserDTO(user);
    }

    private String extractTokenFromHeader(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            throw new RuntimeException("Missing or invalid Authorization header");
        }

        return authorizationHeader.substring(7);
    }
}