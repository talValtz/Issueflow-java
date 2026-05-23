package com.att.tdp.issueflow.model.dto;

import com.att.tdp.issueflow.model.entity.Ticket;
import com.att.tdp.issueflow.model.enums.TicketPriority;
import com.att.tdp.issueflow.model.enums.TicketStatus;
import com.att.tdp.issueflow.model.enums.TicketType;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

public class TicketDTO {

    private String id;
    private String title;
    private String description;
    private TicketStatus status;
    private TicketPriority priority;
    private TicketType type;
    private String projectId;
    private String assigneeId;
    private Instant dueDate;

    @JsonProperty("isOverdue")
    private boolean overdue;

    public TicketDTO() {
    }

    public TicketDTO(Ticket ticket) {
        this.id = ticket.getId();
        this.title = ticket.getTitle();
        this.description = ticket.getDescription();
        this.status = ticket.getStatus();
        this.priority = ticket.getPriority();
        this.type = ticket.getType();
        this.dueDate = ticket.getDueDate();
        this.overdue = ticket.isOverdue();

        if (ticket.getProject() != null) {
            this.projectId = ticket.getProject().getId();
        }

        if (ticket.getAssignee() != null) {
            this.assigneeId = ticket.getAssignee().getId();
        }
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public TicketStatus getStatus() {
        return status;
    }

    public TicketPriority getPriority() {
        return priority;
    }

    public TicketType getType() {
        return type;
    }

    public String getProjectId() {
        return projectId;
    }

    public String getAssigneeId() {
        return assigneeId;
    }

    public Instant getDueDate() {
        return dueDate;
    }

    @JsonProperty("isOverdue")
    public boolean isOverdue() {
        return overdue;
    }
}