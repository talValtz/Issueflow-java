package com.att.tdp.issueflow.model.dto;

import com.att.tdp.issueflow.model.entity.User;

public class MentionedUserDTO {

    private String id;
    private String username;
    private String fullName;

    public MentionedUserDTO() {
    }

    public MentionedUserDTO(User user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.fullName = user.getFullName();
    }

    public String getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }
}