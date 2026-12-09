package com.fixforward.lifecycle.client;

import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
public class HttpProductOwnershipClient implements ProductOwnershipClient {

    private final RestClient restClient;

    public HttpProductOwnershipClient(
            RestClient.Builder builder,
            @Value("${PRODUCT_SERVICE_BASE_URL:http://localhost:8082}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    @Override
    public void verifyOwnedProduct(UUID productId, String authorizationHeader) {
        try {
            restClient.get()
                    .uri("/api/products/{productId}", productId)
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            if (status == HttpStatus.NOT_FOUND.value()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found.", exception);
            }
            if (status == HttpStatus.UNAUTHORIZED.value() || status == HttpStatus.FORBIDDEN.value()) {
                throw new ResponseStatusException(HttpStatus.valueOf(status),
                        "Product ownership could not be verified.", exception);
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Product Service could not verify product ownership.", exception);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Product Service is unavailable.", exception);
        }
    }
}
