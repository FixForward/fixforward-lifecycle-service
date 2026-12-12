package com.fixforward.lifecycle.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Reads customer-owned quotations from Quotation Service. Only an ACCEPTED
 * quotation is authoritative repair-cost evidence for lifecycle calculations.
 */
@Component
public class QuotationClient {
    private static final ParameterizedTypeReference<List<QuotationSummary>> QUOTATIONS =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;

    public QuotationClient(RestClient.Builder builder,
            @Value("${fixforward.quotation.base-url:http://localhost:8085}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    public Optional<LifecycleRepairEstimate> findAcceptedRepairEstimate(
            UUID repairRequestId, String bearerToken) {
        try {
            List<QuotationSummary> quotations = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/quotations")
                            .queryParam("repairRequestId", repairRequestId)
                            .build())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw new QuotationServiceException(response.getStatusCode().value(),
                                "Quotation Service rejected the customer quotation lookup");
                    })
                    .body(QUOTATIONS);

            if (quotations == null || quotations.isEmpty()) {
                return Optional.empty();
            }

            List<QuotationSummary> accepted = quotations.stream()
                    .filter(quotation -> "ACCEPTED".equals(quotation.status()))
                    .toList();
            if (accepted.size() > 1) {
                throw new QuotationServiceException(409,
                        "More than one accepted quotation exists for this repair request");
            }
            if (accepted.isEmpty()) {
                return Optional.empty();
            }

            QuotationSummary quotation = accepted.getFirst();
            if (quotation.id() == null || quotation.total() == null
                    || quotation.currency() == null || quotation.createdAt() == null) {
                throw new QuotationServiceException(502,
                        "Accepted quotation is missing required repair-cost evidence");
            }

            return Optional.of(new LifecycleRepairEstimate(
                    quotation.id(), quotation.total(), quotation.currency(), quotation.createdAt()));
        } catch (RestClientResponseException exception) {
            throw new QuotationServiceException(exception.getStatusCode().value(),
                    "Quotation Service lookup failed");
        }
    }

    public record LifecycleRepairEstimate(
            UUID quotationId, BigDecimal amount, String currency, Instant observedAt) {}

    private record QuotationSummary(
            UUID id, String status, String currency, BigDecimal total, Instant createdAt) {}

    public static class QuotationServiceException extends RuntimeException {
        private final int status;

        public QuotationServiceException(int status, String message) {
            super(message);
            this.status = status;
        }

        public int getStatus() {
            return status;
        }
    }
}
