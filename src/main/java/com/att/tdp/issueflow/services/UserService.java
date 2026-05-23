package com.att.tdp.issueflow.services;

import com.att.tdp.issueflow.model.dto.CreateUserDTO;
import com.att.tdp.issueflow.model.dto.UserUpdateDTO;
import com.att.tdp.issueflow.model.dto.UserDTO;
import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import com.att.tdp.issueflow.model.enums.AuditAction;
import com.att.tdp.issueflow.model.enums.AuditEntityType;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
    }

    public List<UserDTO> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(UserDTO::new)
                .toList();
    }

    public UserDTO getUserById(String id) {
        User user = findUserOrThrow(id);
        return new UserDTO(user);
    }

    public UserDTO addUser(CreateUserDTO createUserDTO) {
        validateCreateUserRequest(createUserDTO);

        if (userRepository.existsByUsername(createUserDTO.getUsername())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Username already exists"
            );
        }

        if (userRepository.existsByEmail(createUserDTO.getEmail())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Email already exists"
            );
        }

        User user = new User();
        user.setUsername(createUserDTO.getUsername());
        user.setEmail(createUserDTO.getEmail());
        user.setFullName(createUserDTO.getFullName());
        user.setRole(createUserDTO.getRole());
        user.setPassword(passwordEncoder.encode(createUserDTO.getPassword()));

        User savedUser = userRepository.save(user);
        auditLogService.logUserAction(AuditAction.CREATE,AuditEntityType.USER,savedUser.getId(),savedUser.getId());

        return new UserDTO(savedUser);
    }

    public UserDTO updateUser(String id, UserUpdateDTO updateUserDTO) {
        User user = findUserOrThrow(id);

        if (updateUserDTO.getFullName() == null || updateUserDTO.getFullName().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Full name is required"
            );
        }

        if (updateUserDTO.getRole() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Role is required"
            );
        }

        user.setFullName(updateUserDTO.getFullName());
        user.setRole(updateUserDTO.getRole());

        User savedUser = userRepository.save(user);
        auditLogService.logUserAction(AuditAction.UPDATE, AuditEntityType.USER, savedUser.getId());

        return new UserDTO(savedUser);
    }

    public boolean deleteUser(String id) {
        User user = userRepository.findById(id).orElse(null);

        if (user == null) {
            return false;
        }

        String deletedUserId = user.getId();
        userRepository.delete(user);
        auditLogService.logUserAction(AuditAction.DELETE,AuditEntityType.USER,deletedUserId);
        
        return true;
    }

    private User findUserOrThrow(String id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found with id: " + id
                ));
    }

    private void validateCreateUserRequest(CreateUserDTO createUserDTO) {
        if (createUserDTO.getUsername() == null || createUserDTO.getUsername().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username is required");
        }

        if (createUserDTO.getEmail() == null || createUserDTO.getEmail().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }

        if (createUserDTO.getFullName() == null || createUserDTO.getFullName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Full name is required");
        }

        if (createUserDTO.getRole() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role is required");
        }

        if (createUserDTO.getPassword() == null || createUserDTO.getPassword().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is required");
        }
    }
}