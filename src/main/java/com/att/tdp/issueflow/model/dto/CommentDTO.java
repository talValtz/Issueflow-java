package com.att.tdp.issueflow.model.dto;

import com.att.tdp.issueflow.model.entity.Comment;

import java.util.List;

public class CommentDTO {

    private String id;
    private String ticketId;
    private String authorId;
    private String content;
    private List<MentionedUserDTO> mentionedUsers;

    public CommentDTO() {
    }

    public CommentDTO(Comment comment, List<MentionedUserDTO> mentionedUsers) {
        this.id = comment.getId();
        this.ticketId = comment.getTicket().getId();
        this.authorId = comment.getAuthor().getId();
        this.content = comment.getContent();
        this.mentionedUsers = mentionedUsers;
    }

    public String getId() {
        return id;
    }

    public String getTicketId() {
        return ticketId;
    }

    public String getAuthorId() {
        return authorId;
    }

    public String getContent() {
        return content;
    }

    public List<MentionedUserDTO> getMentionedUsers() {
        return mentionedUsers;
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setTicketId(String ticketId) {
        this.ticketId = ticketId;
    }

    public void setAuthorId(String authorId) {
        this.authorId = authorId;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public void setMentionedUsers(List<MentionedUserDTO> mentionedUsers) {
        this.mentionedUsers = mentionedUsers;
    }
}