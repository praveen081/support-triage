package com.supportdesk.triage;

public class TriageUnavailableException extends RuntimeException {
    public TriageUnavailableException(String message) {
        super(message);
    }

    public TriageUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
