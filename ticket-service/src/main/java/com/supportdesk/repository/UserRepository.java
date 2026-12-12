package com.supportdesk.repository;

import com.supportdesk.domain.User;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Every agent with the number of tickets they are currently working on
     * (OPEN or IN_PROGRESS), least busy first. Ties are broken by id so the result is deterministic.
     *
     * <p>LEFT JOIN keeps agents that have no tickets at all (their count is 0), and the status
     * filter sits in the ON clause so it does not turn the join into an inner join.
     *
     * <p>Each row is {@code [agentId, agentName, openTickets]}.
     */
    @Query(nativeQuery = true, value = """
            SELECT u.id, u.name, COUNT(t.id) AS open_tickets
            FROM users u
            LEFT JOIN tickets t
                   ON t.assignee_id = u.id
                  AND t.status IN ('OPEN', 'IN_PROGRESS')
            WHERE u.role = 'AGENT'
            GROUP BY u.id, u.name
            ORDER BY COUNT(t.id) ASC, u.id ASC
            """)
    List<Object[]> agentWorkload();
}
