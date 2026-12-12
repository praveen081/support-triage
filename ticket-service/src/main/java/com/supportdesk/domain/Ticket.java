package com.supportdesk.domain;

import com.supportdesk.exception.ConflictException;
import com.supportdesk.triage.TriageResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;

/**
 * Rich domain object: state changes go through methods that enforce the business rules,
 * instead of exposing setters for every field.
 */
@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 4000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Category category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TicketStatus status;

    /** "ML" when the Python service answered, "RULES" when the fallback was used. */
    @Column(name = "triage_source", nullable = false, length = 20)
    private String triageSource;

    @Column(name = "triage_confidence")
    private Double triageConfidence;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "assignee_id")
    private Long assigneeId;

    /** Optimistic locking: two agents editing the same ticket cannot silently overwrite each other. */
    @Version
    private Long version;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    protected Ticket() {
        // required by JPA
    }

    public Ticket(String title, String description, TriageResult triage,
                  Long customerId, Long assigneeId, LocalDateTime now) {
        this.title = title;
        this.description = description;
        this.category = triage.category();
        this.priority = triage.priority();
        this.triageSource = triage.source();
        this.triageConfidence = triage.confidence();
        this.customerId = customerId;
        this.assigneeId = assigneeId;
        this.status = TicketStatus.OPEN;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void changeStatus(TicketStatus next, LocalDateTime now) {
        if (!status.canTransitionTo(next)) {
            throw new ConflictException("Cannot move ticket from " + status + " to " + next);
        }
        this.status = next;
        this.updatedAt = now;
        if (next == TicketStatus.RESOLVED) {
            this.resolvedAt = now;
        } else if (next == TicketStatus.IN_PROGRESS || next == TicketStatus.OPEN) {
            this.resolvedAt = null; // reopened
        }
    }

    public void assignTo(Long agentId, LocalDateTime now) {
        this.assigneeId = agentId;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Category getCategory() { return category; }
    public Priority getPriority() { return priority; }
    public TicketStatus getStatus() { return status; }
    public String getTriageSource() { return triageSource; }
    public Double getTriageConfidence() { return triageConfidence; }
    public Long getCustomerId() { return customerId; }
    public Long getAssigneeId() { return assigneeId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
}
