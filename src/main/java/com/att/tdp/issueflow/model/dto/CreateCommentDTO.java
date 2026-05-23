package com.att.tdp.issueflow.model.dto;

import jakarta.validation.constraints.NotBlank;

public class CreateCommentDTO {

    @NotBlank
    private String authorId;

    @NotBlank
    private String content;

    public CreateCommentDTO() {
    }

    public String getAuthorId() {
        return authorId;
    }

    public String getContent() {
        return content;
    }

    public void setAuthorId(String authorId) {
        this.authorId = authorId;
    }

    public void setContent(String content) {
        this.content = content;
    }
}