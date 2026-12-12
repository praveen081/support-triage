package com.supportdesk.triage;

import static org.assertj.core.api.Assertions.assertThat;

import com.supportdesk.domain.Category;
import com.supportdesk.domain.Priority;
import org.junit.jupiter.api.Test;

class RuleBasedTriageTest {

    private final RuleBasedTriage triage = new RuleBasedTriage();

    @Test
    void billingTicketIsDetected() {
        TriageResult result = triage.triage("Charged twice", "I was charged twice on my invoice, I need a refund");
        assertThat(result.category()).isEqualTo(Category.BILLING);
        assertThat(result.priority()).isEqualTo(Priority.HIGH);
        assertThat(result.source()).isEqualTo("RULES");
    }

    @Test
    void outageIsUrgentAndTechnical() {
        TriageResult result = triage.triage("Production is down", "Our app crashes with an error for all users");
        assertThat(result.category()).isEqualTo(Category.TECHNICAL);
        assertThat(result.priority()).isEqualTo(Priority.URGENT);
    }

    @Test
    void accountTicketIsDetected() {
        TriageResult result = triage.triage("Password reset", "I forgot my password and my account is locked");
        assertThat(result.category()).isEqualTo(Category.ACCOUNT);
    }

    @Test
    void harmlessQuestionIsLowPriorityGeneral() {
        TriageResult result = triage.triage("Quick question", "How do I find the opening hours?");
        assertThat(result.category()).isEqualTo(Category.GENERAL);
        assertThat(result.priority()).isEqualTo(Priority.LOW);
    }

    @Test
    void confidenceStaysInRange() {
        TriageResult result = triage.triage("x", "invoice payment refund billing subscription price receipt charged");
        assertThat(result.confidence()).isBetween(0.0, 1.0);
    }
}
