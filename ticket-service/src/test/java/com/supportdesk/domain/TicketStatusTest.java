package com.supportdesk.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TicketStatusTest {

    @Test
    void happyPathIsAllowed() {
        assertThat(TicketStatus.OPEN.canTransitionTo(TicketStatus.IN_PROGRESS)).isTrue();
        assertThat(TicketStatus.IN_PROGRESS.canTransitionTo(TicketStatus.RESOLVED)).isTrue();
        assertThat(TicketStatus.RESOLVED.canTransitionTo(TicketStatus.CLOSED)).isTrue();
    }

    @Test
    void stepsCannotBeSkipped() {
        assertThat(TicketStatus.OPEN.canTransitionTo(TicketStatus.RESOLVED)).isFalse();
        assertThat(TicketStatus.IN_PROGRESS.canTransitionTo(TicketStatus.CLOSED)).isFalse();
    }

    @Test
    void resolvedTicketCanBeReopened() {
        assertThat(TicketStatus.RESOLVED.canTransitionTo(TicketStatus.IN_PROGRESS)).isTrue();
    }

    @Test
    void closedIsTerminal() {
        for (TicketStatus next : TicketStatus.values()) {
            assertThat(TicketStatus.CLOSED.canTransitionTo(next)).isFalse();
        }
    }

    @Test
    void onlyOpenAndInProgressAreActive() {
        assertThat(TicketStatus.OPEN.isActive()).isTrue();
        assertThat(TicketStatus.IN_PROGRESS.isActive()).isTrue();
        assertThat(TicketStatus.RESOLVED.isActive()).isFalse();
        assertThat(TicketStatus.CLOSED.isActive()).isFalse();
    }
}
