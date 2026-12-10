package com.fixforward.lifecycle.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

/**
 * Calls the Product Service passport endpoint with the original, already
 * authenticated customer access token. Product Service independently verifies
 * the token and enforces product ownership from its signed userId claim.
 */
@Component
public class ProductPassportClient {
    private final RestClient restClient;

    public ProductPassportClient(RestClient.Builder builder,
            @Value("${fixforward.product.base-url}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    public void verifyOwnership(UUID productId, String bearerToken) {
        try {
            restClient.get()
                    .uri("/api/products/{productId}/passport", productId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw new ProductPassportException(response.getStatusCode().value(),
                                "Product Service rejected passport request");
                    })
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw new ProductPassportException(ex.getStatusCode().value(),
                    "Product Service passport request failed");
        }
    }

    public static class ProductPassportException extends RuntimeException {
        private final int status;
        public ProductPassportException(int status, String message) {
            super(message);
            this.status = status;
        }
        public int getStatus() { return status; }
    }
}
