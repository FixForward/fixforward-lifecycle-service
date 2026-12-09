package com.fixforward.lifecycle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.web.client.RestClient;

class LifecycleDownstreamClientTests {

    private final AtomicReference<ExchangeHandler> handler = new AtomicReference<>();
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> handler.get().handle(exchange));
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void productOwnershipCheckForwardsCustomerToken() {
        String customerToken = "Bearer customer-access-token";
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        handler.set(exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION));
            path.set(exchange.getRequestURI().getPath());
            respond(exchange, 204, "");
        });

        UUID productId = UUID.randomUUID();
        new HttpProductOwnershipClient(RestClient.builder(), baseUrl())
                .verifyOwnedProduct(productId, customerToken);

        assertEquals(customerToken, authorization.get());
        assertEquals("/api/products/" + productId, path.get());
    }

    @Test
    void quotationLookupUsesRepairRequestAndCustomerToken() {
        UUID repairRequestId = UUID.randomUUID();
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> query = new AtomicReference<>();
        handler.set(exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION));
            query.set(exchange.getRequestURI().getRawQuery());
            respond(exchange, 200,
                    "[{\"id\":\"d14a02c7-f4e9-4eed-b0d7-f6e0123e8a82\","
                            + "\"status\":\"SUBMITTED\",\"currency\":\"USD\",\"total\":125.50}]");
        });

        var quotations = new HttpQuotationClient(RestClient.builder(), baseUrl())
                .findForRepairRequest(repairRequestId, "Bearer customer-access-token");

        assertEquals("Bearer customer-access-token", authorization.get());
        assertEquals("repairRequestId=" + repairRequestId, query.get());
        assertEquals(1, quotations.size());
        assertEquals("SUBMITTED", quotations.getFirst().status());
        assertEquals("125.50", quotations.getFirst().total().toPlainString());
    }

    @Test
    void explanationUsesMachineTokenAndPostsDeterministicAssessment() {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        handler.set(exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 200,
                    "{\"summary\":\"Repair is viable.\","
                            + "\"recommendation\":\"Repair\",\"disclaimer\":\"Advisory only.\"}");
        });

        var manager = mock(OAuth2AuthorizedClientManager.class);
        var registration = ClientRegistration.withRegistrationId("lifecycle-ai")
                .clientId("lifecycle-client")
                .clientSecret("test-secret")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .tokenUri(baseUrl() + "/oauth2/token")
                .build();
        var accessToken = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER,
                "machine-access-token",
                Instant.now(),
                Instant.now().plusSeconds(60));
        when(manager.authorize(any(OAuth2AuthorizeRequest.class)))
                .thenReturn(new OAuth2AuthorizedClient(registration, "lifecycle-service", accessToken));

        var beanFactory = new StaticListableBeanFactory();
        beanFactory.addBean("authorizedClientManager", manager);
        ObjectProvider<OAuth2AuthorizedClientManager> managerProvider =
                beanFactory.getBeanProvider(OAuth2AuthorizedClientManager.class);
        var request = new LifecycleExplanationRequest(
                UUID.randomUUID(),
                UUID.randomUUID(),
                new java.math.BigDecimal("60"),
                new java.math.BigDecimal("4"),
                "USD",
                java.util.List.of());

        var response = new HttpLifecycleExplanationClient(
                RestClient.builder(), managerProvider, baseUrl()).explain(request);

        assertEquals("Bearer machine-access-token", authorization.get());
        assertTrue(requestBody.get().contains("\"currency\":\"USD\""));
        assertTrue(requestBody.get().contains("\"conditionScore\":60"));
        assertEquals("Repair is viable.", response.summary());
        verify(manager).authorize(any(OAuth2AuthorizeRequest.class));
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        if (!body.isEmpty()) {
            exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE, "application/json");
            exchange.sendResponseHeaders(status, response.length);
            try (var responseBody = exchange.getResponseBody()) {
                responseBody.write(response);
            }
        } else {
            exchange.sendResponseHeaders(status, -1);
            exchange.close();
        }
    }

    @FunctionalInterface
    private interface ExchangeHandler {
        void handle(HttpExchange exchange) throws IOException;
    }
}
