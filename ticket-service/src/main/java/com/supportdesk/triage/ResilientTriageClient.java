package com.supportdesk.triage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * The client the rest of the application uses: try the ML service first, and degrade
 * gracefully to the rule-based triage if it is slow, down, or returns garbage.
 */
@Component
@Primary
public class ResilientTriageClient implements TriageClient {

    private static final Logger log = LoggerFactory.getLogger(ResilientTriageClient.class);

    private final HttpTriageClient primary;
    private final RuleBasedTriage fallback;

    public ResilientTriageClient(HttpTriageClient primary, RuleBasedTriage fallback) {
        this.primary = primary;
        this.fallback = fallback;
    }

    @Override
    public TriageResult triage(String title, String description) {
        try {
            return primary.triage(title, description);
        } catch (TriageUnavailableException e) {
            log.warn("ML triage unavailable ({}), using rule-based fallback", e.getMessage());
            return fallback.triage(title, description);
        }
    }
}
