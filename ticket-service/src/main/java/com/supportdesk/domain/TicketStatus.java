package com.supportdesk.domain;

/**
 * Ticket lifecycle as a small state machine. The allowed transitions live next to the
 * states themselves, so no service or controller can accidentally skip a step.
 *
 * <pre>
 * OPEN --> IN_PROGRESS --> RESOLVED --> CLOSED
 *   |          ^   |           |
 *   |          |   +-----------+   (reopen: RESOLVED --> IN_PROGRESS)
 *   +--------> CLOSED          (close without work, e.g. duplicate)
 * </pre>
 */
public enum TicketStatus {
    OPEN, IN_PROGRESS, RESOLVED, CLOSED;

    public boolean canTransitionTo(TicketStatus next) {
        return switch (this) {
            case OPEN -> next == IN_PROGRESS || next == CLOSED;
            case IN_PROGRESS -> next == RESOLVED || next == OPEN;
            case RESOLVED -> next == CLOSED || next == IN_PROGRESS;
            case CLOSED -> false;
        };
    }

    /** Active tickets count towards an agent's workload. */
    public boolean isActive() {
        return this == OPEN || this == IN_PROGRESS;
    }
}
