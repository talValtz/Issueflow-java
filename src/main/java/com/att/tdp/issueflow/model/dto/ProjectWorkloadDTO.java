package com.att.tdp.issueflow.model.dto;

public class ProjectWorkloadDTO {

    private String userId;
    private String username;
    private long openTicketCount;

    public ProjectWorkloadDTO() {
    }

    public ProjectWorkloadDTO(String userId, String username, long openTicketCount) {
        this.userId = userId;
        this.username = username;
        this.openTicketCount = openTicketCount;
    }

    public String getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public long getOpenTicketCount() {
        return openTicketCount;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public void setOpenTicketCount(long openTicketCount) {
        this.openTicketCount = openTicketCount;
    }
}