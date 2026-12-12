package com.supportdesk.triage;

import com.supportdesk.domain.Category;
import com.supportdesk.domain.Priority;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Simple keyword-based triage. It is the fallback used when the ML service is down,
 * so ticket creation never fails just because the model is unavailable.
 */
@Component
public class RuleBasedTriage implements TriageClient {

    private static final Map<Category, List<String>> CATEGORY_KEYWORDS = new EnumMap<>(Category.class);

    static {
        CATEGORY_KEYWORDS.put(Category.BILLING,
                List.of("invoice", "charged", "refund", "payment", "billing", "subscription", "price", "receipt"));
        CATEGORY_KEYWORDS.put(Category.TECHNICAL,
                List.of("error", "crash", "bug", "not working", "slow", "timeout", "down", "fails", "broken"));
        CATEGORY_KEYWORDS.put(Category.ACCOUNT,
                List.of("password", "login", "log in", "account", "email change", "locked", "2fa", "username"));
    }

    private static final List<String> URGENT = List.of("production", "outage", "data loss", "security", "breach", "all users");
    private static final List<String> HIGH = List.of("cannot", "can't", "unable", "blocked", "asap", "deadline", "twice");
    private static final List<String> LOW = List.of("question", "how do i", "suggestion", "feature request", "feedback");

    @Override
    public TriageResult triage(String title, String description) {
        String text = (title + " " + description).toLowerCase(Locale.ROOT);

        Category bestCategory = Category.GENERAL;
        int bestHits = 0;
        for (Map.Entry<Category, List<String>> entry : CATEGORY_KEYWORDS.entrySet()) {
            int hits = countHits(text, entry.getValue());
            if (hits > bestHits) {
                bestHits = hits;
                bestCategory = entry.getKey();
            }
        }

        Priority priority = Priority.MEDIUM;
        if (countHits(text, URGENT) > 0) {
            priority = Priority.URGENT;
        } else if (countHits(text, HIGH) > 0) {
            priority = Priority.HIGH;
        } else if (countHits(text, LOW) > 0) {
            priority = Priority.LOW;
        }

        double confidence = Math.min(0.9, 0.4 + 0.1 * bestHits);
        return new TriageResult(bestCategory, priority, confidence, "RULES");
    }

    private static int countHits(String text, List<String> keywords) {
        int hits = 0;
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                hits++;
            }
        }
        return hits;
    }
}
