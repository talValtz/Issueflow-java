package com.att.tdp.issueflow.services;

import com.att.tdp.issueflow.model.dto.AuditLogDTO;
import com.att.tdp.issueflow.model.entity.AuditLog;
import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditActor;
import com.att.tdp.issueflow.model.enums.AuditEntityType;
import com.att.tdp.issueflow.repository.AuditLogRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final CurrentUserService currentUserService;

    public AuditLogService(
            AuditLogRepository auditLogRepository,
            CurrentUserService currentUserService
    ) {
        this.auditLogRepository = auditLogRepository;
        this.currentUserService = currentUserService;
    }

    public void logUserAction(
            AuditAction action,
            AuditEntityType entityType,
            String entityId
    ) {
        String performedBy = currentUserService.getCurrentUserId().orElse(null);
        log(action, entityType, entityId, performedBy, AuditActor.USER);
    }

    public void logUserAction(
            AuditAction action,
            AuditEntityType entityType,
            String entityId,
            String fallbackPerformedBy
    ) {
        String performedBy = currentUserService.getCurrentUserId().orElse(fallbackPerformedBy);
        log(action, entityType, entityId, performedBy, AuditActor.USER);
    }

    public void logSystemAction(
            AuditAction action,
            AuditEntityType entityType,
            String entityId
    ) {
        log(action, entityType, entityId, null, AuditActor.SYSTEM);
    }

    public void log(
            AuditAction action,
            AuditEntityType entityType,
            String entityId,
            String performedBy,
            AuditActor actor
    ) {
        AuditLog auditLog = new AuditLog();
        auditLog.setAction(action);
        auditLog.setEntityType(entityType);
        auditLog.setEntityId(entityId);
        auditLog.setPerformedBy(performedBy);
        auditLog.setActor(actor);

        auditLogRepository.save(auditLog);
    }

    public List<AuditLogDTO> getAuditLogs(
            AuditEntityType entityType,
            String entityId,
            AuditAction action,
            AuditActor actor
    ) {
        Specification<AuditLog> specification = buildSpecification(entityType, entityId, action, actor);

        return auditLogRepository.findAll(
                        specification,
                        Sort.by(Sort.Direction.DESC, "timestamp")
                )
                .stream()
                .map(AuditLogDTO::new)
                .toList();
    }

    private Specification<AuditLog> buildSpecification(
            AuditEntityType entityType,
            String entityId,
            AuditAction action,
            AuditActor actor
    ) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (entityType != null) {
                predicates.add(criteriaBuilder.equal(root.get("entityType"), entityType));
            }

            if (entityId != null && !entityId.isBlank()) {
                predicates.add(criteriaBuilder.equal(root.get("entityId"), entityId));
            }

            if (action != null) {
                predicates.add(criteriaBuilder.equal(root.get("action"), action));
            }

            if (actor != null) {
                predicates.add(criteriaBuilder.equal(root.get("actor"), actor));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}