package com.att.tdp.issueflow.model.dto;

public class UpdateProjectDTO {

    private String name;
    private String description;

    public UpdateProjectDTO() {
    }

    public UpdateProjectDTO(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}