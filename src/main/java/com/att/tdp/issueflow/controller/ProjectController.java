package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.model.dto.CreateProjectDTO;
import com.att.tdp.issueflow.model.dto.ProjectDTO;
import com.att.tdp.issueflow.model.dto.UpdateProjectDTO;
import com.att.tdp.issueflow.model.dto.ProjectWorkloadDTO;
import com.att.tdp.issueflow.services.ProjectService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for project management operations.
 * 
 * Handles project creation, retrieval, updating, and lifecycle management.
 * Projects are top-level containers for tickets and team collaboration.
 * 
 * Key Features:
 * - Soft-delete with ADMIN-only restore capability
 * - Workload tracking for auto-assignment decisions
 * - Owner-based access control
 * 
 * Endpoints:
 * - GET /projects - List all active projects
 * - GET /projects/{id} - Get project details
 * - GET /projects/deleted - List deleted projects (ADMIN only)
 * - GET /projects/{id}/workload - Get developer workload for auto-assignment
 * - POST /projects - Create new project
 * - PATCH /projects/{id} - Update project information
 * - DELETE /projects/{id} - Soft-delete project
 * - POST /projects/{id}/restore - Restore deleted project (ADMIN only)
 * 
 * @author IssueFlow Team
 * @version 1.0
 */
@RestController
@RequestMapping("/projects")
public class ProjectController {

    private final ProjectService projectService;

    /**
     * Constructs ProjectController with required ProjectService.
     *
     * @param projectService the project management service
     */
    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    /**
     * Retrieves all active (non-deleted) projects.
     *
     * @return ResponseEntity with list of ProjectDTO objects
     *         Each includes: id, name, description, ownerId, createdAt
     */
    @GetMapping
    public ResponseEntity<List<ProjectDTO>> getAllProjects() {
        return ResponseEntity.ok(projectService.getAllProjects());
    }

    /**
     * Retrieves all soft-deleted projects.
     *
     * ADMIN-only endpoint. Non-admin users receive 403 Forbidden.
     * Allows administrators to review or potentially restore deleted projects.
     *
     * @return ResponseEntity with list of deleted ProjectDTO objects
     */
    @GetMapping("/deleted")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ProjectDTO>> getDeletedProjects() {
        return ResponseEntity.ok(projectService.getDeletedProjects());
    }

    /**
     * Retrieves the current workload of all developers in a project.
     *
     * Workload is calculated as the count of open (non-DONE) tickets for each developer.
     * This information is used for auto-assignment of new tickets to the least-loaded developer.
     *
     * @param projectId the project to analyze
     * @return ResponseEntity with list of ProjectWorkloadDTO containing:
     *         - userId: developer ID
     *         - username: developer username
     *         - openTicketCount: count of non-DONE tickets assigned to developer
     *         Sorted by openTicketCount (ascending)
     * @throws EntityNotFoundException if project doesn't exist
     */
    @GetMapping("/{projectId}/workload")
    public ResponseEntity<List<ProjectWorkloadDTO>> getProjectWorkload(
            @PathVariable String projectId) {
        return ResponseEntity.ok(projectService.getProjectWorkload(projectId));
    }

    /**
     * Retrieves a specific project by ID.
     *
     * @param projectId the project to retrieve
     * @return ResponseEntity with ProjectDTO
     * @throws EntityNotFoundException if project not found
     */
    @GetMapping("/{projectId}")
    public ResponseEntity<ProjectDTO> getProjectById(@PathVariable String projectId) {
        return ResponseEntity.ok(projectService.getProjectById(projectId));
    }

    /**
     * Creates a new project.
     *
     * Required fields:
     * - name: project name
     * - ownerId: user ID of the project owner (must be existing user)
     * 
     * Optional fields:
     * - description: project description
     *
     * @param createProjectDTO project creation details
     * @return ResponseEntity with created ProjectDTO (includes generated project ID)
     * @throws BadRequestException if validation fails
     * @throws EntityNotFoundException if owner doesn't exist
     */
    @PostMapping
    public ResponseEntity<ProjectDTO> createProject(@RequestBody CreateProjectDTO createProjectDTO) {
        return ResponseEntity.ok(projectService.createProject(createProjectDTO));
    }

    /**
     * Updates an existing project's information.
     *
     * Can update: name, description
     * Cannot update: owner (project ownership is immutable)
     *
     * @param projectId the project to update
     * @param updateProjectDTO fields to update
     * @return ResponseEntity with 200 OK
     * @throws EntityNotFoundException if project not found
     * @throws BadRequestException if validation fails
     */
    @PatchMapping("/{projectId}")
    public ResponseEntity<Void> updateProject(
            @PathVariable String projectId,
            @RequestBody UpdateProjectDTO updateProjectDTO
    ) {
        projectService.updateProject(projectId, updateProjectDTO);
        return ResponseEntity.ok().build();
    }

    /**
     * Soft-deletes a project from the system.
     *
     * Soft-deleted projects:
     * - Hidden from GET /projects
     * - Visible in GET /projects/deleted (ADMIN only)
     * - Can be restored via POST /projects/{id}/restore (ADMIN only)
     * - Affected tickets are also soft-deleted
     * - Remain in database for audit purposes
     *
     * @param projectId the project to delete
     * @return ResponseEntity with 200 OK
     * @throws EntityNotFoundException if project not found
     */
    @DeleteMapping("/{projectId}")
    public ResponseEntity<Void> softDeleteProject(@PathVariable String projectId) {
        projectService.softDeleteProject(projectId);
        return ResponseEntity.ok().build();
    }

    /**
     * Restores a soft-deleted project back to active status.
     *
     * ADMIN-only endpoint. Non-admin users receive 403 Forbidden.
     * Restoration may also restore related soft-deleted tickets.
     *
     * @param projectId the project to restore
     * @return ResponseEntity with 200 OK
     * @throws EntityNotFoundException if project not found or not currently deleted
     * @throws AccessDeniedException if user is not ADMIN
     */
    @PostMapping("/{projectId}/restore")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> restoreProject(@PathVariable String projectId) {
        projectService.restoreProject(projectId);
        return ResponseEntity.ok().build();
    }
}