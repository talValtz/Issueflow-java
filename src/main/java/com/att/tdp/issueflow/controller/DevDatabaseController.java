package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.model.enums.Role;
import com.att.tdp.issueflow.repository.AttachmentRepository;
import com.att.tdp.issueflow.repository.AuditLogRepository;
import com.att.tdp.issueflow.repository.CommentMentionRepository;
import com.att.tdp.issueflow.repository.CommentRepository;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.repository.TicketDependencyRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Development-only controller for resetting the local database.
 *
 * This controller is active only when the "dev" Spring profile is enabled.
 * It should not be available in production or in the final deployed environment.
 *
 * The endpoint is useful during manual development and API testing because it
 * clears all application data and recreates a known default user.
 */
@RestController
@Profile("dev")
public class DevDatabaseController {

    private final AuditLogRepository auditLogRepository;
    private final CommentRepository commentRepository;
    private final TicketRepository ticketRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TicketDependencyRepository ticketDependencyRepository;
    private final AttachmentRepository attachmentRepository;
    private final CommentMentionRepository commentMentionRepository;

    public DevDatabaseController(
            AuditLogRepository auditLogRepository,
            CommentRepository commentRepository,
            TicketRepository ticketRepository,
            ProjectRepository projectRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TicketDependencyRepository ticketDependencyRepository,
            AttachmentRepository attachmentRepository,
            CommentMentionRepository commentMentionRepository
    ) {
        this.auditLogRepository = auditLogRepository;
        this.commentRepository = commentRepository;
        this.ticketRepository = ticketRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.ticketDependencyRepository = ticketDependencyRepository;
        this.attachmentRepository = attachmentRepository;
        this.commentMentionRepository = commentMentionRepository;
    }

    /**
     * Resets the development database to a known clean state.
     *
     * Records are deleted in dependency order to avoid foreign-key constraint errors:
     * - attachments and dependencies reference tickets
     * - comment mentions reference comments and users
     * - comments reference tickets and users
     * - tickets reference projects and users
     * - projects reference users
     *
     * After clearing the data, the method creates a default developer user:
     * username: jdoe
     * password: secret
     *
     * @return information about the default user created after the reset
     */
    @PostMapping("/dev/reset-db")
    public ResponseEntity<Map<String, Object>> resetDatabase() {
        auditLogRepository.deleteAll();
        attachmentRepository.deleteAll();
        commentMentionRepository.deleteAll();
        commentRepository.deleteAll();
        ticketDependencyRepository.deleteAll();
        ticketRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        User defaultUser = new User();
        defaultUser.setUsername("jdoe");
        defaultUser.setEmail("jdoe@example.com");
        defaultUser.setFullName("John Doe");
        defaultUser.setRole(Role.DEVELOPER);
        defaultUser.setPassword(passwordEncoder.encode("secret"));

        User savedUser = userRepository.save(defaultUser);

        return ResponseEntity.ok(Map.of(
                "message", "Database reset successfully",
                "defaultUsername", "jdoe",
                "defaultPassword", "secret",
                "defaultUserId", savedUser.getId()
        ));
    }
}