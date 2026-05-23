package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.model.entity.User;
import com.att.tdp.issueflow.model.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, String> {

    Optional<User> findByUsername(String username);

    Optional<User> findByUsernameIgnoreCase(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    @Query("""
            select distinct u
            from User u
            where u.role = :role
            and (
                u.id in (
                    select p.owner.id
                    from Project p
                    where p.id = :projectId
                )
                or u.id in (
                    select t.assignee.id
                    from Ticket t
                    where t.project.id = :projectId
                    and t.assignee is not null
                    and t.deleted = false
                )
            )
            order by u.createdAt asc
            """)
    List<User> findUsersLinkedToProjectByRoleOrderByCreatedAtAsc(
            @Param("projectId") String projectId,
            @Param("role") Role role
    );
}