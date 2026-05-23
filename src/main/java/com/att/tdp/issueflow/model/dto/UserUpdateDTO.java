package com.att.tdp.issueflow.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.att.tdp.issueflow.model.enums.Role;


public class UserUpdateDTO {

    @NotBlank
    private String fullName;

    @NotNull
    private Role role;

    public UserUpdateDTO() {
    }

    public UserUpdateDTO(String fullName, Role role) {
        this.fullName = fullName;
        this.role = role;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }
}
