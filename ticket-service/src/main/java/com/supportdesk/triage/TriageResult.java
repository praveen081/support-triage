package com.supportdesk.triage;

import com.supportdesk.domain.Category;
import com.supportdesk.domain.Priority;

public record TriageResult(Category category, Priority priority, double confidence, String source) {
}
