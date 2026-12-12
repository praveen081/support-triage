package com.supportdesk.service;

import com.supportdesk.domain.Category;
import com.supportdesk.domain.Comment;
import com.supportdesk.domain.Priority;
import com.supportdesk.domain.Role;
import com.supportdesk.domain.Ticket;
import com.supportdesk.domain.TicketStatus;
import com.supportdesk.domain.User;
import com.supportdesk.exception.BadRequestException;
import com.supportdesk.exception.ForbiddenException;
import com.supportdesk.exception.NotFoundException;
import com.supportdesk.exception.UnauthorizedException;
import com.supportdesk.repository.CommentRepository;
import com.supportdesk.repository.TicketRepository;
import com.supportdesk.repository.UserRepository;
import com.supportdesk.triage.TriageClient;
import com.supportdesk.triage.TriageResult;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketService {

    private static final int MAX_PAGE_SIZE = 100;

    private final TicketRepository tickets;
    private final UserRepository users;
    private final CommentRepository comments;
    private final TriageClient triage;
    private final Clock clock;

    public TicketService(TicketRepository tickets, UserRepository users, CommentRepository comments,
                         TriageClient triage, Clock clock) {
        this.tickets = tickets;
        this.users = users;
        this.comments = comments;
        this.triage = triage;
        this.clock = clock;
    }

    /**
     * Deliberately NOT @Transactional: the HTTP call to the ML service must not hold a
     * database transaction (and a pooled connection) open while it waits on the network.
     */
    public Ticket create(Long userId, String title, String description) {
        User user = requireUser(userId);
        TriageResult result = triage.triage(title, description);
        Long assigneeId = leastLoadedAgentId();
        Ticket ticket = new Ticket(title.trim(), description.trim(), result,
                user.getId(), assigneeId, now());
        return tickets.save(ticket);
    }

    @Transactional(readOnly = true)
    public Page<Ticket> list(Long userId, TicketStatus status, Category category, Priority priority,
                             Long assigneeId, int page, int size) {
        User user = requireUser(userId);

        Specification<Ticket> spec = Specification.where(null);
        if (user.getRole() == Role.CUSTOMER) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("customerId"), user.getId()));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (category != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("category"), category));
        }
        if (priority != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("priority"), priority));
        }
        if (assigneeId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("assigneeId"), assigneeId));
        }

        int safeSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));
        int safePage = Math.max(0, page);
        return tickets.findAll(spec, PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @Transactional(readOnly = true)
    public Ticket get(Long userId, Long ticketId) {
        User user = requireUser(userId);
        Ticket ticket = findTicket(ticketId);
        assertCanView(user, ticket);
        return ticket;
    }

    @Transactional
    public Ticket changeStatus(Long userId, Long ticketId, TicketStatus next) {
        User user = requireUser(userId);
        Ticket ticket = findTicket(ticketId);

        boolean allowed = switch (user.getRole()) {
            case ADMIN -> true;
            case AGENT -> user.getId().equals(ticket.getAssigneeId());
            case CUSTOMER -> user.getId().equals(ticket.getCustomerId()) && next == TicketStatus.CLOSED;
        };
        if (!allowed) {
            throw new ForbiddenException("You are not allowed to change this ticket's status");
        }

        ticket.changeStatus(next, now());
        return tickets.save(ticket);
    }

    @Transactional
    public Ticket assign(Long userId, Long ticketId, Long assigneeId) {
        User user = requireUser(userId);
        if (user.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only admins can assign tickets");
        }
        User assignee = users.findById(assigneeId)
                .orElseThrow(() -> new BadRequestException("Assignee does not exist"));
        if (assignee.getRole() != Role.AGENT) {
            throw new BadRequestException("Assignee must be an agent");
        }
        Ticket ticket = findTicket(ticketId);
        ticket.assignTo(assignee.getId(), now());
        return tickets.save(ticket);
    }

    @Transactional
    public Comment addComment(Long userId, Long ticketId, String body) {
        User user = requireUser(userId);
        Ticket ticket = findTicket(ticketId);
        assertCanView(user, ticket);
        return comments.save(new Comment(ticket.getId(), user.getId(), body.trim(), now()));
    }

    @Transactional(readOnly = true)
    public List<Comment> comments(Long userId, Long ticketId) {
        User user = requireUser(userId);
        Ticket ticket = findTicket(ticketId);
        assertCanView(user, ticket);
        return comments.findByTicketIdOrderByCreatedAtAsc(ticket.getId());
    }

    public User requireUser(Long userId) {
        if (userId == null) {
            throw new UnauthorizedException("Missing X-User-Id header");
        }
        return users.findById(userId).orElseThrow(() -> new UnauthorizedException("Unknown user"));
    }

    private Ticket findTicket(Long ticketId) {
        return tickets.findById(ticketId).orElseThrow(() -> new NotFoundException("Ticket not found"));
    }

    private void assertCanView(User user, Ticket ticket) {
        if (user.getRole() == Role.CUSTOMER && !user.getId().equals(ticket.getCustomerId())) {
            throw new ForbiddenException("You can only access your own tickets");
        }
    }

    /** Least busy agent first; null when the system has no agents yet. */
    private Long leastLoadedAgentId() {
        List<Object[]> workload = users.agentWorkload();
        if (workload.isEmpty()) {
            return null;
        }
        return ((Number) workload.get(0)[0]).longValue();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
