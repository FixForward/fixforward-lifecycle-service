package com.fixforward.lifecycle.api;

import com.fixforward.lifecycle.domain.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record LifecycleResponses(
        UUID id,
        UUID productId,
        BigDecimal conditionScore,
        BigDecimal ageYears,
        Instant createdAt,
        String currency,
        List<Option> options) {

    public record Option(
            UUID id,
            OptionType type,
            boolean feasible,
            CalculationStatus calculationStatus,
            Integer rank,
            BigDecimal score,
            BigDecimal estimatedValue,
            String explanation) {}

    public static LifecycleResponses of(LifecycleAssessment assessment) {
        return new LifecycleResponses(
                assessment.getId(),
                assessment.getProductId(),
                assessment.getConditionScore(),
                assessment.getAgeYears(),
                assessment.getCreatedAt(),
                assessment.getCurrency(),
                assessment.getOptions().stream()
                        .sorted(Comparator
                                .comparing((LifecycleOption option) -> option.getRank() == null
                                        ? Integer.MAX_VALUE : option.getRank())
                                .thenComparing(option -> option.getType().name()))
                        .map(option -> new Option(
                                option.getId(),
                                option.getType(),
                                option.isFeasible(),
                                option.getCalculationStatus(),
                                option.getRank(),
                                option.getScore(),
                                option.getEstimatedValue(),
                                option.getExplanation()))
                        .toList());
    }
}
