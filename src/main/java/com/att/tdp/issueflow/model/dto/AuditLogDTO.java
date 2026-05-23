package com.att.tdp.issueflow.model.dto;

import com.att.tdp.issueflow.model.entity.AuditLog;
import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditActor;
import com.att.tdp.issueflow.model.enums.AuditEntityType;

import java.time.Instant;

public class AuditLogDTO {

    private String id;
    private AuditAction action;
    private AuditEntityType entityType;
    private String entityId;
    private String performedBy;
    private AuditActor actor;
    private Instant timestamp;

    public AuditLogDTO() {
    }

    public AuditLogDTO(AuditLog auditLog) {
        this.id = auditLog.getId();
        this.action = auditLog.getAction();
        this.entityType = auditLog.getEntityType();
        this.entityId = auditLog.getEntityId();
        this.performedBy = auditLog.getPerformedBy();
        this.actor = auditLog.getActor();
        this.timestamp = auditLog.getTimestamp();
    }

    public String getId() {
        return id;
    }

    public AuditAction getAction() {
        return action;
    }

    public AuditEntityType getEntityType() {
        return entityType;
    }

    public String getEntityId() {
        return entityId;
    }

    public String getPerformedBy() {
        return performedBy;
    }

    public AuditActor getActor() {
        return actor;
    }

    public Instant getTimestamp() {
        return timestamp;
    }
}