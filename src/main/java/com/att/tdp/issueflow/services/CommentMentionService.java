package com.att.tdp.issueflow.services;

import com.att.tdp.issueflow.model.dto.CommentDTO;
import com.att.tdp.issueflow.model.dto.MentionedUserDTO;
import com.att.tdp.issueflow.model.dto.MentionsResponseDTO;
import com.att.tdp.issueflow.model.entity.Comment;
import com.att.tdp.issueflow.model.entity.CommentMention;
import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.repository.CommentMentionRepository;
import com.att.tdp.issueflow.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class CommentMentionService {

    private static final Pattern MENTION_PATTERN = Pattern.compile("@([A-Za-z0-9_.-]+)");

    private final CommentMentionRepository commentMentionRepository;
    private final UserRepository userRepository;

    public CommentMentionService(
            CommentMentionRepository commentMentionRepository,
            UserRepository userRepository
    ) {
        this.commentMentionRepository = commentMentionRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void syncMentions(Comment comment) {
        Set<User> desiredMentionedUsers = extractMentionedUsers(comment.getContent());

        List<CommentMention> existingMentions = commentMentionRepository.findByCommentId(comment.getId());

        Set<String> desiredUserIds = new HashSet<>();
        for (User user : desiredMentionedUsers) {
            desiredUserIds.add(user.getId());
        }

        Set<String> existingUserIds = new HashSet<>();
        for (CommentMention existingMention : existingMentions) {
            existingUserIds.add(existingMention.getMentionedUser().getId());
        }

        for (CommentMention existingMention : existingMentions) {
            String existingUserId = existingMention.getMentionedUser().getId();

            if (!desiredUserIds.contains(existingUserId)) {
                commentMentionRepository.delete(existingMention);
            }
        }

        for (User desiredUser : desiredMentionedUsers) {
            if (!existingUserIds.contains(desiredUser.getId())) {
                CommentMention mention = new CommentMention();
                mention.setComment(comment);
                mention.setMentionedUser(desiredUser);

                commentMentionRepository.save(mention);
            }
        }
    }

    @Transactional
    public void deleteMentionsForComment(Comment comment) {
        commentMentionRepository.deleteByCommentId(comment.getId());
    }

    @Transactional(readOnly = true)
    public List<MentionedUserDTO> getMentionedUsers(Comment comment) {
        return commentMentionRepository.findByCommentId(comment.getId())
                .stream()
                .map(CommentMention::getMentionedUser)
                .map(MentionedUserDTO::new)
                .toList();
    }

    @Transactional(readOnly = true)
    public MentionsResponseDTO getMentionsForUser(String userId, int page, int pageSize) {
        userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found with id: " + userId
                ));

        int safePage = Math.max(page, 1);
        int safePageSize = Math.max(pageSize, 1);

        PageRequest pageRequest = PageRequest.of(safePage - 1, safePageSize);

        Page<CommentMention> mentionsPage =
                commentMentionRepository.findByMentionedUserIdAndCommentDeletedFalseOrderByCommentCreatedAtDesc(
                        userId,
                        pageRequest
                );

        List<CommentDTO> comments = mentionsPage.getContent()
                .stream()
                .map(CommentMention::getComment)
                .distinct()
                .map(comment -> new CommentDTO(comment, getMentionedUsers(comment)))
                .toList();

        return new MentionsResponseDTO(
                comments,
                mentionsPage.getTotalElements(),
                safePage
        );
    }

    private Set<User> extractMentionedUsers(String content) {
        if (content == null || content.isBlank()) {
            return Set.of();
        }

        Set<String> usernamesLowerCase = new LinkedHashSet<>();
        Matcher matcher = MENTION_PATTERN.matcher(content);

        while (matcher.find()) {
            usernamesLowerCase.add(matcher.group(1).toLowerCase());
        }

        Set<User> users = new LinkedHashSet<>();

        for (String username : usernamesLowerCase) {
            userRepository.findByUsernameIgnoreCase(username)
                    .ifPresent(users::add);
        }

        return users;
    }
}