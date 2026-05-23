package com.att.tdp.issueflow.model.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "ticket_dependencies",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_ticket_dependency_pair",
                        columnNames = {"blocked_ticket_id", "blocker_ticket_id"}
                )
        }
)
public class TicketDependency extends BaseEntity {

    private Ticket blockedTicket;
    private Ticket blockerTicket;
    private LocalDateTime createdAt;

    public TicketDependency() {
    }

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blocked_ticket_id", nullable = false)
    public Ticket getBlockedTicket() {
        return blockedTicket;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blocker_ticket_id", nullable = false)
    public Ticket getBlockerTicket() {
        return blockerTicket;
    }

    @Column(nullable = false, updatable = false)
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setBlockedTicket(Ticket blockedTicket) {
        this.blockedTicket = blockedTicket;
    }

    public void setBlockerTicket(Ticket blockerTicket) {
        this.blockerTicket = blockerTicket;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}