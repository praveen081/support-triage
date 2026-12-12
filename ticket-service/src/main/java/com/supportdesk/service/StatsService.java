package com.supportdesk.service;

import com.supportdesk.domain.Category;
import com.supportdesk.domain.Priority;
import com.supportdesk.domain.TicketStatus;
import com.supportdesk.domain.User;
import com.supportdesk.exception.ForbiddenException;
import com.supportdesk.repository.TicketRepository;
import com.supportdesk.repository.UserRepository;
import com.supportdesk.web.dto.StatsSummary;
import com.supportdesk.web.dto.StatsSummary.AgentWorkload;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StatsService {

    private final TicketRepository tickets;
    private final UserRepository users;
    private final TicketService ticketService;

    public StatsService(TicketRepository tickets, UserRepository users, TicketService ticketService) {
        this.tickets = tickets;
        this.users = users;
        this.ticketService = ticketService;
    }

    @Transactional(readOnly = true)
    public StatsSummary summary(Long userId) {
        User user = ticketService.requireUser(userId);
        if (!user.isStaff()) {
            throw new ForbiddenException("Only staff can view statistics");
        }

        Map<String, Long> byStatus = zeroed(TicketStatus.values());
        fill(byStatus, tickets.countByStatus());
        Map<String, Long> byCategory = zeroed(Category.values());
        fill(byCategory, tickets.countByCategory());
        Map<String, Long> byPriority = zeroed(Priority.values());
        fill(byPriority, tickets.countByPriority());

        List<AgentWorkload> workload = new ArrayList<>();
        for (Object[] row : users.agentWorkload()) {
            workload.add(new AgentWorkload(((Number) row[0]).longValue(), (String) row[1],
                    ((Number) row[2]).longValue()));
        }

        return new StatsSummary(byStatus, byCategory, byPriority, averageResolutionHours(), workload);
    }

    private Double averageResolutionHours() {
        List<Object[]> rows = tickets.resolvedTimestamps();
        if (rows.isEmpty()) {
            return null;
        }
        long totalMinutes = 0;
        for (Object[] row : rows) {
            totalMinutes += Duration.between((LocalDateTime) row[0], (LocalDateTime) row[1]).toMinutes();
        }
        double hours = totalMinutes / 60.0 / rows.size();
        return Math.round(hours * 100.0) / 100.0;
    }

    private static Map<String, Long> zeroed(Enum<?>[] values) {
        Map<String, Long> map = new LinkedHashMap<>();
        for (Enum<?> value : values) {
            map.put(value.name(), 0L);
        }
        return map;
    }

    private static void fill(Map<String, Long> target, List<Object[]> rows) {
        for (Object[] row : rows) {
            target.put(((Enum<?>) row[0]).name(), ((Number) row[1]).longValue());
        }
    }
}
