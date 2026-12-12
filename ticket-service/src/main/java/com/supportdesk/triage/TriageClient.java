package com.supportdesk.triage;

/** Strategy interface: "given a ticket's text, decide its category and priority". */
public interface TriageClient {
    TriageResult triage(String title, String description);
}
