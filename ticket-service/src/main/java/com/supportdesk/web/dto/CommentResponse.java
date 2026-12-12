package com.supportdesk.web.dto;

import com.supportdesk.domain.Comment;
import java.time.LocalDateTime;

public record CommentResponse(Long id, Long ticketId, Long authorId, String body, LocalDateTime createdAt) {

    public static CommentResponse from(Comment c) {
        return new CommentResponse(c.getId(), c.getTicketId(), c.getAuthorId(), c.getBody(), c.getCreatedAt());
    }
}
