package com.att.tdp.issueflow.model.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "comment_mentions",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_comment_mention_pair",
                        columnNames = {"comment_id", "mentioned_user_id"}
                )
        }
)
public class CommentMention extends BaseEntity {

    private Comment comment;
    private User mentionedUser;
    private LocalDateTime createdAt;

    public CommentMention() {
    }

    @PrePersist
    public void onCreate() {
        createdAt = LocalDateTime.now();
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comment_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    public Comment getComment() {
        return comment;
    }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mentioned_user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    public User getMentionedUser() {
        return mentionedUser;
    }

    @Column(nullable = false, updatable = false)
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setComment(Comment comment) {
        this.comment = comment;
    }

    public void setMentionedUser(User mentionedUser) {
        this.mentionedUser = mentionedUser;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}