package com.fixforward.lifecycle.api;

import com.fixforward.lifecycle.service.ProductPassportClient;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.ResourceAccessException;

import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;

class ApiExceptionHandlerTests {
    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void mapsMissingAssessmentToNotFound() {
        assertThat(handler.notFound(new NoSuchElementException("Assessment not found")).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void mapsInvalidInputToBadRequest() {
        assertThat(handler.invalidRequest(new IllegalArgumentException("invalid")).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void mapsProductOwnershipDenialToForbidden() {
        var response = handler.productFailure(
                new ProductPassportClient.ProductPassportException(403, "denied"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).containsEntry("error", "Product ownership could not be verified");
    }

    @Test
    void mapsProductTransportFailureToBadGateway() {
        assertThat(handler.productTransportFailure(new ResourceAccessException("timeout")).getStatusCode())
                .isEqualTo(HttpStatus.BAD_GATEWAY);
    }

    @Test
    void mapsUnexpectedFailuresToInternalServerErrorWithoutLeakingDetails() {
        var response = handler.internalFailure(new IllegalStateException("database password or SQL details"));
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).containsEntry("error", "An internal lifecycle service error occurred");
        assertThat(response.getBody().toString()).doesNotContain("database password");
    }
}
