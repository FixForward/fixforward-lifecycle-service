package com.fixforward.lifecycle.api;

import com.fixforward.lifecycle.service.LifecycleService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/lifecycle-assessments")
public class LifecycleController {

    private final LifecycleService lifecycleService;

    public LifecycleController(LifecycleService lifecycleService) {
        this.lifecycleService = lifecycleService;
    }

    @PostMapping
    public ResponseEntity<LifecycleResponses> create(
            @Valid @RequestBody LifecycleRequests.Create request,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                lifecycleService.create(request, customerId(jwt), bearerToken(jwt)));
    }

    @GetMapping("/{id}")
    public LifecycleResponses get(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        return lifecycleService.get(id, customerId(jwt));
    }

    @GetMapping
    public List<LifecycleResponses> list(@AuthenticationPrincipal Jwt jwt) {
        return lifecycleService.list(customerId(jwt));
    }

    private UUID customerId(Jwt jwt) {
        String userId = jwt == null ? null : jwt.getClaimAsString("userId");
        if (userId == null || userId.isBlank()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Authenticated userId claim is missing.");
        }
        try {
            return UUID.fromString(userId);
        } catch (IllegalArgumentException exception) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Authenticated userId claim is invalid.", exception);
        }
    }

    private String bearerToken(Jwt jwt) {
        if (jwt == null || jwt.getTokenValue() == null || jwt.getTokenValue().isBlank()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Authenticated bearer token is missing.");
        }
        return "Bearer " + jwt.getTokenValue();
    }
}
