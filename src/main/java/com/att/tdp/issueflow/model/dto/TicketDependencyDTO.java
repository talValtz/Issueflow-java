package com.att.tdp.issueflow.model.dto;

import com.att.tdp.issueflow.model.entity.TicketDependency;

public class TicketDependencyDTO {

    private String id;
    private String ticketId;
    private String blockedBy;

    public TicketDependencyDTO() {
    }

    public TicketDependencyDTO(TicketDependency dependency) {
        this.id = dependency.getId();
        this.ticketId = dependency.getBlockedTicket().getId();
        this.blockedBy = dependency.getBlockerTicket().getId();
    }

    public String getId() {
        return id;
    }

    public String getTicketId() {
        return ticketId;
    }

    public String getBlockedBy() {
        return blockedBy;
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setTicketId(String ticketId) {
        this.ticketId = ticketId;
    }

    public void setBlockedBy(String blockedBy) {
        this.blockedBy = blockedBy;
    }
}