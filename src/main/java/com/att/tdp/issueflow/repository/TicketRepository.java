package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.model.entity.Ticket;
import com.att.tdp.issueflow.model.enums.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, String> {

    Optional<Ticket> findByIdAndDeletedFalse(String id);

    List<Ticket> findByProjectIdAndDeletedFalse(String projectId);

    List<Ticket> findByProjectIdAndDeletedTrue(String projectId);

    Optional<Ticket> findByIdAndDeletedTrue(String id);

    long countByAssigneeIdAndProjectIdAndStatusNotAndDeletedFalse(
            String assigneeId,
            String projectId,
            TicketStatus status);

    List<Ticket> findByDeletedFalseAndDueDateIsNotNullAndDueDateBeforeAndStatusNot(
            Instant now,
            TicketStatus status);
}