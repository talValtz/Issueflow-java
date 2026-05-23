package com.att.tdp.issueflow.controller;

import com.att.tdp.issueflow.model.dto.CommentDTO;
import com.att.tdp.issueflow.model.dto.CreateCommentDTO;
import com.att.tdp.issueflow.model.dto.UpdateCommentDTO;
import com.att.tdp.issueflow.services.CommentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for comment management on tickets.
 * 
 * Handles creation, retrieval, updating, and deletion of comments.
 * Comments support @mention functionality for notifying other users.
 * 
 * Mention Behavior:
 * - @username mentions are automatically detected in comment content
 * - Mentioned users are validated and stored separately
 * - Unknown usernames are silently ignored
 * - Duplicate mentions are deduplicated
 * - API returns mentionedUsers array with user details for each mention
 * 
 * Concurrency Control:
 * - Optimistic locking via @Version prevents concurrent edit conflicts
 * 
 * Endpoints (all nested under /tickets/{ticketId}/comments):
 * - GET / - List all comments for a ticket
 * - POST / - Add new comment (with @mention parsing)
 * - PATCH /{commentId} - Update comment content
 * - DELETE /{commentId} - Delete comment
 * 
 * @author IssueFlow Team
 * @version 1.0
 */
@RestController
@RequestMapping("/tickets/{ticketId}/comments")
public class CommentController {

    private final CommentService commentService;

    /**
     * Constructs CommentController with required CommentService.
     *
     * @param commentService the comment management service
     */
    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    /**
     * Retrieves all comments for a specific ticket.
     *
     * Results include @mention information for each comment.
     *
     * @param ticketId the ticket to retrieve comments for
     * @return ResponseEntity with list of CommentDTO objects
     *         Each includes: id, ticketId, authorId, content, mentionedUsers[]
     * @throws EntityNotFoundException if ticket doesn't exist
     */
    @GetMapping
    public ResponseEntity<List<CommentDTO>> getCommentsForTicket(@PathVariable String ticketId) {
        return ResponseEntity.ok(commentService.getCommentsForTicket(ticketId));
    }

    /**
     * Adds a new comment to a ticket.
     *
     * The comment content is scanned for @username mentions:
     * - Existing users referenced with @username are added to mentionedUsers
     * - Unknown usernames are ignored
     * - Duplicates are deduplicated
     *
     * Required fields:
     * - authorId: user ID of the author
     * - content: comment text (must not be empty)
     * 
     * Optional fields:
     * - none
     *
     * @param ticketId the target ticket
     * @param createCommentDTO comment details (content, authorId)
     * @return ResponseEntity with created CommentDTO including:
     *         - id: generated comment ID
     *         - mentionedUsers: array of @mentioned users
     *         - createdAt: timestamp
     * @throws EntityNotFoundException if ticket or author doesn't exist
     * @throws BadRequestException if content is empty
     */
    @PostMapping
    public ResponseEntity<CommentDTO> addComment(
            @PathVariable String ticketId,
            @Valid @RequestBody CreateCommentDTO createCommentDTO
    ) {
        return ResponseEntity.ok(commentService.addComment(ticketId, createCommentDTO));
    }

    /**
     * Updates an existing comment's content.
     *
     * Mention parsing is re-run on the updated content.
     * Uses optimistic locking to prevent concurrent modification conflicts.
     *
     * @param ticketId the ticket containing the comment
     * @param commentId the comment to update
     * @param updateCommentDTO new comment content
     * @return ResponseEntity with 200 OK
     * @throws EntityNotFoundException if ticket or comment not found
     * @throws BadRequestException if new content is empty
     * @throws ConflictException if optimistic lock fails (concurrent edit detected)
     */
    @PatchMapping("/{commentId}")
    public ResponseEntity<Void> updateComment(
            @PathVariable String ticketId,
            @PathVariable String commentId,
            @Valid @RequestBody UpdateCommentDTO updateCommentDTO
    ) {
        commentService.updateComment(ticketId, commentId, updateCommentDTO);
        return ResponseEntity.ok().build();
    }

    /**
     * Deletes a comment from a ticket.
     *
     * @param ticketId the ticket containing the comment
     * @param commentId the comment to delete
     * @return ResponseEntity with 200 OK
     * @throws EntityNotFoundException if ticket or comment not found
     */
    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(
            @PathVariable String ticketId,
            @PathVariable String commentId
    ) {
        commentService.deleteComment(ticketId, commentId);
        return ResponseEntity.ok().build();
    }
}