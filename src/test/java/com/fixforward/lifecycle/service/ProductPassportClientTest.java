package com.fixforward.lifecycle.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ProductPassportClientTest {
    private MockRestServiceServer server;
    private ProductPassportClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ProductPassportClient(builder, "http://product.test");
    }

    @Test
    void forwardsOriginalBearerTokenToPassportEndpoint() {
        UUID productId = UUID.randomUUID();
        String token = "signed.customer.token";

        server.expect(requestTo("http://product.test/api/products/" + productId + "/passport"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess());

        client.verifyOwnership(productId, token);
        server.verify();
    }

    @Test
    void failsClosedWhenProductServiceRejectsOwnership() {
        UUID productId = UUID.randomUUID();
        server.expect(requestTo("http://product.test/api/products/" + productId + "/passport"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> client.verifyOwnership(productId, "customer-token"))
                .isInstanceOf(ProductPassportClient.ProductPassportException.class)
                .satisfies(error -> assertThat(
                        ((ProductPassportClient.ProductPassportException) error).getStatus())
                        .isEqualTo(403));
        server.verify();
    }

    @Test
    void failsClosedWhenProductServiceIsUnavailable() {
        UUID productId = UUID.randomUUID();
        server.expect(requestTo("http://product.test/api/products/" + productId + "/passport"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.verifyOwnership(productId, "customer-token"))
                .isInstanceOf(ProductPassportClient.ProductPassportException.class)
                .satisfies(error -> assertThat(
                        ((ProductPassportClient.ProductPassportException) error).getStatus())
                        .isEqualTo(503));
        server.verify();
    }
}
