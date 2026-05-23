package com.att.tdp.issueflow.model.dto;

import jakarta.validation.constraints.NotBlank;

public class CreateTicketDependencyDTO {

    @NotBlank
    private String blockedBy;

    public CreateTicketDependencyDTO() {
    }

    public String getBlockedBy() {
        return blockedBy;
    }

    public void setBlockedBy(String blockedBy) {
        this.blockedBy = blockedBy;
    }
}