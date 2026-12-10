package com.fixforward.lifecycle.service;

import com.fixforward.lifecycle.api.LifecycleResponses;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class LifecycleExplanationService {
    private final LifecycleService lifecycleService;
    private final LifecycleExplanationClient explanationClient;

    public LifecycleExplanationService(
            LifecycleService lifecycleService,
            LifecycleExplanationClient explanationClient) {
        this.lifecycleService = lifecycleService;
        this.explanationClient = explanationClient;
    }

    public LifecycleExplanationClient.Explanation explain(UUID assessmentId, UUID customerId) {
        LifecycleResponses assessment = lifecycleService.getForCustomer(assessmentId, customerId);
        if (assessment.currency() == null || assessment.currency().isBlank()) {
            throw new IllegalStateException("A sourced currency is required before requesting an AI explanation");
        }
        var snapshot = new LifecycleExplanationClient.LifecycleAssessmentSnapshot(
                assessment.id(),
                assessment.currency(),
                assessment.options().stream()
                        .map(option -> new LifecycleExplanationClient.OptionSnapshot(
                                option.type().name(),
                                option.feasible(),
                                option.calculationStatus().name(),
                                option.rank(),
                                option.score(),
                                option.estimatedValue(),
                                option.explanation()))
                        .toList());
        return explanationClient.explain(snapshot);
    }
}
