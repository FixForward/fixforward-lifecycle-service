package com.fixforward.lifecycle.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Calls the internal AI Service for narrative-only explanations.
 * Deterministic calculations and lifecycle decisions remain in this service.
 */
@Component
public class LifecycleExplanationClient {
    private final RestClient restClient;
    private final String serviceToken;

    public LifecycleExplanationClient(
            RestClient.Builder builder,
            @Value("${fixforward.ai.base-url:http://localhost:8084}") String baseUrl,
            @Value("${fixforward.ai.service-token:}") String serviceToken) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.serviceToken = serviceToken == null ? "" : serviceToken;
    }

    public Explanation explain(LifecycleAssessmentSnapshot assessment) {
        if (serviceToken.isBlank()) {
            throw new LifecycleExplanationException(503, "AI explanation service authentication is not configured");
        }
        try {
            Explanation response = restClient.post()
                    .uri("/api/v1/lifecycle-explanations")
                    .header("X-Service-Token", serviceToken)
                    .body(assessment)
                    .retrieve()
                    .body(Explanation.class);
            if (response == null) {
                throw new LifecycleExplanationException(502, "AI explanation service returned an empty response");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw new LifecycleExplanationException(502, "AI explanation service could not complete the request");
        } catch (org.springframework.web.client.ResourceAccessException exception) {
            throw new LifecycleExplanationException(502, "AI explanation service is unavailable");
        }
    }

    public record LifecycleAssessmentSnapshot(
            UUID assessmentId,
            String currency,
            List<OptionSnapshot> options) {}

    public record OptionSnapshot(
            String type,
            Boolean feasible,
            String calculationStatus,
            Integer rank,
            BigDecimal score,
            BigDecimal estimatedValue,
            String explanation) {}

    public record Explanation(
            String summary,
            List<OptionExplanation> optionExplanations,
            List<String> limitations,
            String disclaimer) {}

    public record OptionExplanation(String type, String explanation) {}

    public static class LifecycleExplanationException extends RuntimeException {
        private final int status;
        public LifecycleExplanationException(int status, String message) {
            super(message);
            this.status = status;
        }
        public int getStatus() { return status; }
    }
}
