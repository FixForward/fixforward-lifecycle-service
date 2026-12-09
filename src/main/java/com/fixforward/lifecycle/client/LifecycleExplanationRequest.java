package com.fixforward.lifecycle.client;

import com.fixforward.lifecycle.domain.OptionType;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record LifecycleExplanationRequest(
        UUID assessmentId,
        UUID productId,
        BigDecimal conditionScore,
        BigDecimal ageYears,
        String currency,
        List<Option> rankedOptions) {

    public record Option(
            OptionType type,
            int rank,
            boolean feasible,
            BigDecimal netValue,
            String deterministicExplanation) {
    }
}
