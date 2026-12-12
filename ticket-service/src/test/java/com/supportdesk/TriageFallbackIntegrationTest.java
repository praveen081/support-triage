package com.supportdesk;

import static org.assertj.core.api.Assertions.assertThat;

import com.supportdesk.domain.Category;
import com.supportdesk.triage.TriageClient;
import com.supportdesk.triage.TriageResult;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** The ML service is unreachable (nothing listens on port 1), so the rule-based fallback must answer. */
@SpringBootTest(properties = {
        "triage.service.enabled=true",
        "triage.service.url=http://localhost:1",
        "triage.service.timeout-ms=500",
        "app.seed-demo-data=false"
})
class TriageFallbackIntegrationTest {

    @Autowired
    private TriageClient triageClient;

    @Test
    void fallsBackToRulesWhenMlServiceIsDown() {
        TriageResult result = triageClient.triage("Refund please", "I was charged twice on my invoice");

        assertThat(result.source()).isEqualTo("RULES");
        assertThat(result.category()).isEqualTo(Category.BILLING);
    }
}
