package com.supportdesk.web.dto;

import java.util.List;
import java.util.Map;

public record StatsSummary(
        Map<String, Long> byStatus,
        Map<String, Long> byCategory,
        Map<String, Long> byPriority,
        Double averageResolutionHours,
        List<AgentWorkload> agentWorkload) {

    public record AgentWorkload(Long agentId, String name, long activeTickets) {
    }
}
