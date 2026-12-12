package com.supportdesk.repository;

import com.supportdesk.domain.Ticket;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface TicketRepository extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

    @Query("select t.status, count(t) from Ticket t group by t.status")
    List<Object[]> countByStatus();

    @Query("select t.category, count(t) from Ticket t group by t.category")
    List<Object[]> countByCategory();

    @Query("select t.priority, count(t) from Ticket t group by t.priority")
    List<Object[]> countByPriority();

    /** Rows are {@code [createdAt, resolvedAt]}. */
    @Query("select t.createdAt, t.resolvedAt from Ticket t where t.resolvedAt is not null")
    List<Object[]> resolvedTimestamps();

    long countByAssigneeId(Long assigneeId);
}
