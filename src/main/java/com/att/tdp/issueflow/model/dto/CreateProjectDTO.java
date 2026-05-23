package com.att.tdp.issueflow.model.dto;

public class CreateProjectDTO {

    private String name;
    private String description;
    private String ownerId;

    public CreateProjectDTO() {
    }

    public CreateProjectDTO(String name, String description, String ownerId) {
        this.name = name;
        this.description = description;
        this.ownerId = ownerId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId;
    }
}