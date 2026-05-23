package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.model.dto.AuditLogDTO;
import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditActor;
import com.att.tdp.issueflow.model.enums.AuditEntityType;
import com.att.tdp.issueflow.services.AuditLogService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller responsible for exposing audit log records.
 *
 * Audit logs provide a history of state-changing actions in the system,
 * such as creating, updating, deleting, restoring, importing, or automatic system actions.
 */
@RestController
@RequestMapping("/audit-logs")
public class AuditLogController {

    private final AuditLogService auditLogService;

    /**
     * Creates the controller and injects the audit log service.
     *
     * @param auditLogService service that handles audit log retrieval and filtering
     */
    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    /**
     * Retrieves audit logs, optionally filtered by entity type, entity id, action, or actor.
     *
     * Supported optional filters:
     * - entityType: the type of entity affected, such as USER, PROJECT, TICKET, COMMENT
     * - entityId: the id of the affected entity
     * - action: the action performed, such as CREATE, UPDATE, DELETE, RESTORE
     * - actor: whether the action was performed by USER or SYSTEM
     *
     * Example:
     * GET /audit-logs?entityType=TICKET&action=CREATE
     *
     * @param entityType optional entity type filter
     * @param entityId optional entity id filter
     * @param action optional action filter
     * @param actor optional actor filter
     * @return list of audit logs matching the provided filters
     */
    @GetMapping
    public ResponseEntity<List<AuditLogDTO>> getAuditLogs(
            @RequestParam(required = false) AuditEntityType entityType,
            @RequestParam(required = false) String entityId,
            @RequestParam(required = false) AuditAction action,
            @RequestParam(required = false) AuditActor actor
    ) {
        return ResponseEntity.ok(
                auditLogService.getAuditLogs(entityType, entityId, action, actor)
        );
    }
}