package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.model.entity.CommentMention;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommentMentionRepository extends JpaRepository<CommentMention, String> {

    List<CommentMention> findByCommentId(String commentId);

    void deleteByCommentId(String commentId);

    Page<CommentMention> findByMentionedUserIdAndCommentDeletedFalseOrderByCommentCreatedAtDesc(
            String mentionedUserId,
            Pageable pageable
    );
}