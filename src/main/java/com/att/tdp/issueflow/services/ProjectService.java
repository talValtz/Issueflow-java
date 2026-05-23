package com.att.tdp.issueflow.services;

import com.att.tdp.issueflow.model.dto.CreateProjectDTO;
import com.att.tdp.issueflow.model.dto.ProjectDTO;
import com.att.tdp.issueflow.model.dto.UpdateProjectDTO;
import com.att.tdp.issueflow.model.entity.Project;
import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.List;

import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditEntityType;
import com.att.tdp.issueflow.model.dto.ProjectWorkloadDTO;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final AutoAssignmentService autoAssignmentService;

    public ProjectService(ProjectRepository projectRepository, UserRepository userRepository,
            AuditLogService auditLogService, AutoAssignmentService autoAssignmentService) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.autoAssignmentService = autoAssignmentService;
    }

    public List<ProjectDTO> getAllProjects() {
        return projectRepository.findByDeletedFalse()
                .stream()
                .map(ProjectDTO::new)
                .toList();
    }

    public ProjectDTO getProjectById(String projectId) {
        Project project = findActiveProjectOrThrow(projectId);
        return new ProjectDTO(project);
    }

    public ProjectDTO createProject(CreateProjectDTO createProjectDTO) {
        validateCreateProjectRequest(createProjectDTO);

        User owner = userRepository.findById(createProjectDTO.getOwnerId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Owner user not found with id: " + createProjectDTO.getOwnerId()));

        Project project = new Project();
        project.setName(createProjectDTO.getName());
        project.setDescription(createProjectDTO.getDescription());
        project.setOwner(owner);
        project.setDeleted(false);

        Project savedProject = projectRepository.save(project);
        auditLogService.logUserAction(
                AuditAction.CREATE,
                AuditEntityType.PROJECT,
                savedProject.getId(),
                owner.getId());
        return new ProjectDTO(savedProject);
    }

    public void updateProject(String projectId, UpdateProjectDTO updateProjectDTO) {
        Project project = findActiveProjectOrThrow(projectId);

        if (updateProjectDTO.getName() != null) {
            if (updateProjectDTO.getName().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project name cannot be blank");
            }

            project.setName(updateProjectDTO.getName());
        }

        if (updateProjectDTO.getDescription() != null) {
            project.setDescription(updateProjectDTO.getDescription());
        }

        projectRepository.save(project);
        auditLogService.logUserAction(
                AuditAction.UPDATE,
                AuditEntityType.PROJECT,
                project.getId(),
                project.getOwner().getId());
    }

    public void softDeleteProject(String projectId) {
        Project project = findActiveProjectOrThrow(projectId);

        project.setDeleted(true);
        projectRepository.save(project);
        auditLogService.logUserAction(
                AuditAction.DELETE,
                AuditEntityType.PROJECT,
                project.getId());
    }

    private Project findActiveProjectOrThrow(String projectId) {
        return projectRepository.findByIdAndDeletedFalse(projectId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found with id: " + projectId));
    }

    private void validateCreateProjectRequest(CreateProjectDTO createProjectDTO) {
        if (createProjectDTO.getName() == null || createProjectDTO.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project name is required");
        }

        if (createProjectDTO.getOwnerId() == null || createProjectDTO.getOwnerId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Owner id is required");
        }
    }

    public List<ProjectDTO> getDeletedProjects() {
        return projectRepository.findByDeletedTrue()
                .stream()
                .map(ProjectDTO::new)
                .toList();
    }

    public void restoreProject(String projectId) {
        Project project = projectRepository.findByIdAndDeletedTrue(projectId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Deleted project not found with id: " + projectId));

        project.setDeleted(false);
        projectRepository.save(project);

        auditLogService.logUserAction(
                AuditAction.RESTORE,
                AuditEntityType.PROJECT,
                project.getId());
    }

    public List<ProjectWorkloadDTO> getProjectWorkload(String projectId) {
        return autoAssignmentService.getProjectWorkload(projectId);
    }
}