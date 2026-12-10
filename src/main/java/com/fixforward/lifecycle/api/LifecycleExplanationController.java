package com.fixforward.lifecycle.api;

import com.fixforward.lifecycle.service.LifecycleExplanationClient;
import com.fixforward.lifecycle.service.LifecycleExplanationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Customer-scoped narrative explanation endpoint; assessment data remains authoritative. */
@RestController
@RequestMapping("/api/v1/lifecycle-assessments")
public class LifecycleExplanationController {
    private final LifecycleExplanationService service;

    public LifecycleExplanationController(LifecycleExplanationService service) {
        this.service = service;
    }

    @GetMapping("/{id}/explanation")
    public LifecycleExplanationClient.Explanation explain(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getClaimAsString("userId");
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("Authenticated token is missing userId");
        }
        return service.explain(id, UUID.fromString(userId));
    }
}
