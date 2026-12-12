package com.supportdesk.web.dto;

import com.supportdesk.domain.TicketStatus;
import jakarta.validation.constraints.NotNull;

public record StatusUpdateRequest(@NotNull TicketStatus status) {
}
