package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.model.entity.TicketDependency;
import com.att.tdp.issueflow.model.enums.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketDependencyRepository extends JpaRepository<TicketDependency, String> {

    boolean existsByBlockedTicketIdAndBlockerTicketId(
            String blockedTicketId,
            String blockerTicketId
    );

    Optional<TicketDependency> findByBlockedTicketIdAndBlockerTicketId(
            String blockedTicketId,
            String blockerTicketId
    );

    List<TicketDependency> findByBlockedTicketIdAndBlockerTicketDeletedFalseOrderByCreatedAtAsc(
            String blockedTicketId
    );

    long countByBlockedTicketIdAndBlockerTicketStatusNotAndBlockerTicketDeletedFalse(
            String blockedTicketId,
            TicketStatus status
    );

    void deleteByBlockedTicketIdOrBlockerTicketId(
            String blockedTicketId,
            String blockerTicketId
    );
}