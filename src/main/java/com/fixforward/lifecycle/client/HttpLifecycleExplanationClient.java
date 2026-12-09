package com.fixforward.lifecycle.client;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class HttpLifecycleExplanationClient implements LifecycleExplanationClient {

    private final RestClient restClient;
    private final ObjectProvider<OAuth2AuthorizedClientManager> authorizedClientManager;

    public HttpLifecycleExplanationClient(
            RestClient.Builder builder,
            ObjectProvider<OAuth2AuthorizedClientManager> authorizedClientManager,
            @Value("${AI_SERVICE_BASE_URL:http://localhost:8084}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.authorizedClientManager = authorizedClientManager;
    }

    @Override
    public LifecycleExplanationResponse explain(LifecycleExplanationRequest request) {
        OAuth2AuthorizedClientManager manager = authorizedClientManager.getIfAvailable();
        if (manager == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Lifecycle-to-AI OAuth2 client credentials are not configured.");
        }
        final OAuth2AuthorizedClient client;
        try {
            client = manager.authorize(OAuth2AuthorizeRequest
                    .withClientRegistrationId("lifecycle-ai")
                    .principal("fixforward-lifecycle-service")
                    .build());
        } catch (OAuth2AuthorizationException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Identity Service could not issue an AI Service access token.", exception);
        }
        if (client == null || client.getAccessToken() == null) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Identity Service did not issue an AI Service access token.");
        }
        try {
            LifecycleExplanationResponse response = restClient.post()
                    .uri("/api/v1/lifecycle-explanations")
                    .headers(headers -> headers.setBearerAuth(client.getAccessToken().getTokenValue()))
                    .body(request)
                    .retrieve()
                    .body(LifecycleExplanationResponse.class);
            if (response == null || response.summary() == null || response.summary().isBlank()
                    || response.recommendation() == null || response.recommendation().isBlank()
                    || response.disclaimer() == null || response.disclaimer().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "AI Service returned an incomplete lifecycle explanation.");
            }
            return response;
        } catch (RestClientResponseException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "AI Service could not generate a lifecycle explanation.", exception);
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "AI Service is unavailable.", exception);
        }
    }
}
