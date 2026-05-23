package com.att.tdp.issueflow.services;

import com.att.tdp.issueflow.model.dto.ProjectWorkloadDTO;
import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.model.enums.Role;
import com.att.tdp.issueflow.model.enums.TicketStatus;
import com.att.tdp.issueflow.repository.ProjectRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class AutoAssignmentService {

    private final UserRepository userRepository;
    private final TicketRepository ticketRepository;
    private final ProjectRepository projectRepository;

    public AutoAssignmentService(
            UserRepository userRepository,
            TicketRepository ticketRepository,
            ProjectRepository projectRepository
    ) {
        this.userRepository = userRepository;
        this.ticketRepository = ticketRepository;
        this.projectRepository = projectRepository;
    }

    public Optional<User> selectAssigneeForProject(String projectId) {
        List<User> developers = userRepository.findUsersLinkedToProjectByRoleOrderByCreatedAtAsc(
                projectId,
                Role.DEVELOPER
        );

        if (developers.isEmpty()) {
            return Optional.empty();
        }

        return developers.stream()
                .min(Comparator
                        .comparingLong((User user) -> getOpenTicketCount(user.getId(), projectId))
                        .thenComparing(User::getCreatedAt));
    }

    public List<ProjectWorkloadDTO> getProjectWorkload(String projectId) {
        projectRepository.findByIdAndDeletedFalse(projectId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Project not found with id: " + projectId
                ));

        List<User> developers = userRepository.findUsersLinkedToProjectByRoleOrderByCreatedAtAsc(
                projectId,
                Role.DEVELOPER
        );

        return developers.stream()
                .map(user -> new ProjectWorkloadDTO(
                        user.getId(),
                        user.getUsername(),
                        getOpenTicketCount(user.getId(), projectId)
                ))
                .sorted(Comparator.comparingLong(ProjectWorkloadDTO::getOpenTicketCount))
                .toList();
    }

    private long getOpenTicketCount(String userId, String projectId) {
        return ticketRepository.countByAssigneeIdAndProjectIdAndStatusNotAndDeletedFalse(
                userId,
                projectId,
                TicketStatus.DONE
        );
    }
}