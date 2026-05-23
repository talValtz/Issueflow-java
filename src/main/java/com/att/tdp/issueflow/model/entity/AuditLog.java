package com.att.tdp.issueflow.model.entity;

import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditActor;
import com.att.tdp.issueflow.model.enums.AuditEntityType;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "audit_logs")
public class AuditLog extends BaseEntity {

    private AuditAction action;
    private AuditEntityType entityType;
    private String entityId;
    private String performedBy;
    private AuditActor actor;
    private Instant timestamp;

    public AuditLog() {
    }

    @PrePersist
    public void onCreate() {
        timestamp = Instant.now();
    }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public AuditAction getAction() {
        return action;
    }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public AuditEntityType getEntityType() {
        return entityType;
    }

    @Column(nullable = true)
    public String getEntityId() {
        return entityId;
    }

    @Column(nullable = true)
    public String getPerformedBy() {
        return performedBy;
    }

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public AuditActor getActor() {
        return actor;
    }

    @Column(name = "performed_at", nullable = false, updatable = false)
    public Instant getTimestamp() {
        return timestamp;
    }

    public void setAction(AuditAction action) {
        this.action = action;
    }

    public void setEntityType(AuditEntityType entityType) {
        this.entityType = entityType;
    }

    public void setEntityId(String entityId) {
        this.entityId = entityId;
    }

    public void setPerformedBy(String performedBy) {
        this.performedBy = performedBy;
    }

    public void setActor(AuditActor actor) {
        this.actor = actor;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
}