package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.model.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, String> {

    List<Comment> findByTicketIdAndDeletedFalseOrderByCreatedAtAsc(String ticketId);

    Optional<Comment> findByIdAndTicketIdAndDeletedFalse(String id, String ticketId);
}