package com.supportdesk.web.dto;

import jakarta.validation.constraints.NotNull;

public record AssignRequest(@NotNull Long assigneeId) {
}
