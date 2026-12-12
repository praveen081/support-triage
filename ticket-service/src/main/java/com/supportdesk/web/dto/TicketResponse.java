package com.supportdesk.web.dto;

import com.supportdesk.domain.Category;
import com.supportdesk.domain.Priority;
import com.supportdesk.domain.Ticket;
import com.supportdesk.domain.TicketStatus;
import java.time.LocalDateTime;

public record TicketResponse(
        Long id,
        String title,
        String description,
        Category category,
        Priority priority,
        TicketStatus status,
        String triageSource,
        Double triageConfidence,
        Long customerId,
        Long assigneeId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime resolvedAt) {

    public static TicketResponse from(Ticket t) {
        return new TicketResponse(t.getId(), t.getTitle(), t.getDescription(), t.getCategory(),
                t.getPriority(), t.getStatus(), t.getTriageSource(), t.getTriageConfidence(),
                t.getCustomerId(), t.getAssigneeId(), t.getCreatedAt(), t.getUpdatedAt(), t.getResolvedAt());
    }
}
