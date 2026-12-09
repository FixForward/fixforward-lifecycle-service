package com.fixforward.lifecycle.client;

public record LifecycleExplanationResponse(
        String summary,
        String recommendation,
        String disclaimer) {
}
