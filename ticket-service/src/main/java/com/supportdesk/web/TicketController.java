package com.supportdesk.web;

import com.supportdesk.domain.Category;
import com.supportdesk.domain.Priority;
import com.supportdesk.domain.TicketStatus;
import com.supportdesk.service.TicketService;
import com.supportdesk.web.dto.AssignRequest;
import com.supportdesk.web.dto.CommentRequest;
import com.supportdesk.web.dto.CommentResponse;
import com.supportdesk.web.dto.CreateTicketRequest;
import com.supportdesk.web.dto.PagedResult;
import com.supportdesk.web.dto.StatusUpdateRequest;
import com.supportdesk.web.dto.TicketResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The caller is identified by the X-User-Id header. This keeps the demo simple; a real
 * deployment would replace it with JWT / OAuth (see docs/WALKTHROUGH.md).
 */
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private static final String USER_HEADER = "X-User-Id";

    private final TicketService service;

    public TicketController(TicketService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TicketResponse create(@RequestHeader(name = USER_HEADER, required = false) Long userId,
                                 @Valid @RequestBody CreateTicketRequest request) {
        return TicketResponse.from(service.create(userId, request.title(), request.description()));
    }

    @GetMapping
    public PagedResult<TicketResponse> list(@RequestHeader(name = USER_HEADER, required = false) Long userId,
                                            @RequestParam(required = false) TicketStatus status,
                                            @RequestParam(required = false) Category category,
                                            @RequestParam(required = false) Priority priority,
                                            @RequestParam(required = false) Long assigneeId,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        return PagedResult.from(
                service.list(userId, status, category, priority, assigneeId, page, size),
                TicketResponse::from);
    }

    @GetMapping("/{id}")
    public TicketResponse get(@RequestHeader(name = USER_HEADER, required = false) Long userId,
                              @PathVariable Long id) {
        return TicketResponse.from(service.get(userId, id));
    }

    @PatchMapping("/{id}/status")
    public TicketResponse changeStatus(@RequestHeader(name = USER_HEADER, required = false) Long userId,
                                       @PathVariable Long id,
                                       @Valid @RequestBody StatusUpdateRequest request) {
        return TicketResponse.from(service.changeStatus(userId, id, request.status()));
    }

    @PatchMapping("/{id}/assignee")
    public TicketResponse assign(@RequestHeader(name = USER_HEADER, required = false) Long userId,
                                 @PathVariable Long id,
                                 @Valid @RequestBody AssignRequest request) {
        return TicketResponse.from(service.assign(userId, id, request.assigneeId()));
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse addComment(@RequestHeader(name = USER_HEADER, required = false) Long userId,
                                      @PathVariable Long id,
                                      @Valid @RequestBody CommentRequest request) {
        return CommentResponse.from(service.addComment(userId, id, request.body()));
    }

    @GetMapping("/{id}/comments")
    public List<CommentResponse> comments(@RequestHeader(name = USER_HEADER, required = false) Long userId,
                                          @PathVariable Long id) {
        return service.comments(userId, id).stream().map(CommentResponse::from).toList();
    }
}
