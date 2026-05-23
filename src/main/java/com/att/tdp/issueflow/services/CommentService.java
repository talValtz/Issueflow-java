package com.att.tdp.issueflow.services;

import com.att.tdp.issueflow.model.dto.CommentDTO;
import com.att.tdp.issueflow.model.dto.CreateCommentDTO;
import com.att.tdp.issueflow.model.dto.UpdateCommentDTO;
import com.att.tdp.issueflow.model.entity.Comment;
import com.att.tdp.issueflow.model.entity.Ticket;
import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditEntityType;
import com.att.tdp.issueflow.repository.CommentRepository;
import com.att.tdp.issueflow.repository.TicketRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final CommentMentionService commentMentionService;

    public CommentService(
            CommentRepository commentRepository,
            TicketRepository ticketRepository,
            UserRepository userRepository,
            AuditLogService auditLogService,
            CommentMentionService commentMentionService
    ) {
        this.commentRepository = commentRepository;
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.commentMentionService = commentMentionService;
    }

    @Transactional(readOnly = true)
    public List<CommentDTO> getCommentsForTicket(String ticketId) {
        findActiveTicketOrThrow(ticketId);

        return commentRepository.findByTicketIdAndDeletedFalseOrderByCreatedAtAsc(ticketId)
                .stream()
                .map(this::toCommentDTO)
                .toList();
    }

    @Transactional
    public CommentDTO addComment(String ticketId, CreateCommentDTO createCommentDTO) {
        validateContent(createCommentDTO.getContent());

        Ticket ticket = findActiveTicketOrThrow(ticketId);

        User author = userRepository.findById(createCommentDTO.getAuthorId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Author user not found with id: " + createCommentDTO.getAuthorId()
                ));

        Comment comment = new Comment();
        comment.setTicket(ticket);
        comment.setAuthor(author);
        comment.setContent(createCommentDTO.getContent());
        comment.setDeleted(false);

        Comment savedComment = commentRepository.save(comment);

        commentMentionService.syncMentions(savedComment);

        auditLogService.logUserAction(
                AuditAction.CREATE,
                AuditEntityType.COMMENT,
                savedComment.getId(),
                author.getId()
        );

        return toCommentDTO(savedComment);
    }

    @Transactional
    public void updateComment(String ticketId, String commentId, UpdateCommentDTO updateCommentDTO) {
        validateContent(updateCommentDTO.getContent());

        findActiveTicketOrThrow(ticketId);

        Comment comment = findActiveCommentOrThrow(ticketId, commentId);

        comment.setContent(updateCommentDTO.getContent());
        Comment savedComment = commentRepository.save(comment);

        commentMentionService.syncMentions(savedComment);

        auditLogService.logUserAction(
                AuditAction.UPDATE,
                AuditEntityType.COMMENT,
                savedComment.getId()
        );
    }

    @Transactional
    public void deleteComment(String ticketId, String commentId) {
        findActiveTicketOrThrow(ticketId);

        Comment comment = findActiveCommentOrThrow(ticketId, commentId);

        commentMentionService.deleteMentionsForComment(comment);

        comment.setDeleted(true);
        commentRepository.save(comment);

        auditLogService.logUserAction(
                AuditAction.DELETE,
                AuditEntityType.COMMENT,
                comment.getId()
        );
    }

    private Ticket findActiveTicketOrThrow(String ticketId) {
        return ticketRepository.findByIdAndDeletedFalse(ticketId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ticket not found with id: " + ticketId
                ));
    }

    private Comment findActiveCommentOrThrow(String ticketId, String commentId) {
        return commentRepository.findByIdAndTicketIdAndDeletedFalse(commentId, ticketId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Comment not found with id: " + commentId + " for ticket id: " + ticketId
                ));
    }

    private void validateContent(String content) {
        if (content == null || content.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Comment content is required"
            );
        }
    }

    private CommentDTO toCommentDTO(Comment comment) {
        return new CommentDTO(
                comment,
                commentMentionService.getMentionedUsers(comment)
        );
    }
}