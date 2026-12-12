package com.fixforward.lifecycle.api;

import com.fixforward.lifecycle.service.LifecycleService;
import com.fixforward.lifecycle.service.ProductPassportClient;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/lifecycle-assessments")
public class LifecycleController {
    private final LifecycleService service;
    private final ProductPassportClient productPassportClient;

    public LifecycleController(LifecycleService service, ProductPassportClient productPassportClient) {
        this.service = service;
        this.productPassportClient = productPassportClient;
    }

    @PostMapping
    public ResponseEntity<LifecycleResponses> create(
            @Valid @RequestBody LifecycleRequests.Create request,
            @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getClaimAsString("userId");
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("Authenticated token is missing userId");
        }
        UUID authenticatedCustomerId;
        try {
            authenticatedCustomerId = UUID.fromString(userId);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Authenticated token contains invalid userId");
        }

        // Never trust customerId supplied in the request body.
        productPassportClient.verifyOwnership(request.productId(), jwt.getTokenValue());
        LifecycleRequests.Create trustedRequest = new LifecycleRequests.Create(
                request.productId(), authenticatedCustomerId, request.repairRequestId(),
                request.conditionScore(), request.ageYears(), request.inputs());
        return ResponseEntity.status(201).body(service.create(trustedRequest, jwt.getTokenValue()));
    }

    @GetMapping("/{id}")
    public LifecycleResponses get(@PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        // Ownership is enforced by the service query below; no body identity is accepted.
        String userId = jwt.getClaimAsString("userId");
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("Authenticated token is missing userId");
        }
        return service.getForCustomer(id, UUID.fromString(userId));
    }
}
