package com.supportdesk.triage;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.supportdesk.domain.Category;
import com.supportdesk.domain.Priority;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Calls the Python ML service. Any failure is reported as {@link TriageUnavailableException}. */
@Component
public class HttpTriageClient implements TriageClient {

    private final HttpClient http;
    private final ObjectMapper mapper;
    private final URI endpoint;
    private final Duration timeout;
    private final boolean enabled;

    public HttpTriageClient(ObjectMapper mapper,
                            @Value("${triage.service.url}") String baseUrl,
                            @Value("${triage.service.timeout-ms}") long timeoutMs,
                            @Value("${triage.service.enabled}") boolean enabled) {
        this.mapper = mapper;
        this.timeout = Duration.ofMillis(timeoutMs);
        this.enabled = enabled;
        this.endpoint = URI.create(baseUrl.replaceAll("/+$", "") + "/predict");
        // Force HTTP/1.1: the default client attempts an h2c upgrade on cleartext connections,
        // which makes uvicorn reject POST bodies with HTTP 422 (found by the contract test).
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(timeout)
                .build();
    }

    @Override
    public TriageResult triage(String title, String description) {
        if (!enabled) {
            throw new TriageUnavailableException("Triage service is disabled");
        }
        try {
            String body = mapper.writeValueAsString(Map.of("title", title, "description", description));
            HttpRequest request = HttpRequest.newBuilder(endpoint)
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new TriageUnavailableException("Triage service returned HTTP " + response.statusCode());
            }

            JsonNode json = mapper.readTree(response.body());
            Category category = Category.valueOf(json.get("category").asText());
            Priority priority = Priority.valueOf(json.get("priority").asText());
            double confidence = json.get("confidence").asDouble();
            return new TriageResult(category, priority, confidence, "ML");

        } catch (IOException e) {
            throw new TriageUnavailableException("Could not reach triage service: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TriageUnavailableException("Interrupted while calling triage service", e);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new TriageUnavailableException("Unexpected response from triage service", e);
        }
    }
}
