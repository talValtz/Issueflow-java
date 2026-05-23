package com.att.tdp.issueflow.services;

import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class CurrentUserService {

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<String> getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || authentication.getName() == null) {
            return Optional.empty();
        }

        String username = authentication.getName();

        if ("anonymousUser".equals(username)) {
            return Optional.empty();
        }

        return userRepository.findByUsername(username)
                .map(User::getId);
    }
}