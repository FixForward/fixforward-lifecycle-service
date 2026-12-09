package com.fixforward.lifecycle.api;

import com.fixforward.lifecycle.domain.LifecycleAssessment;
import com.fixforward.lifecycle.domain.LifecycleOption;
import com.fixforward.lifecycle.domain.OptionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LifecycleResponses(
        UUID id,
        UUID productId,
        UUID repairRequestId,
        BigDecimal conditionScore,
        BigDecimal ageYears,
        String currency,
        Instant createdAt,
        List<Option> options,
        Explanation explanation) {

    public record Option(
            UUID id,
            OptionType type,
            int rank,
            boolean feasible,
            BigDecimal netValue,
            String explanation) {
    }

    public record Explanation(String summary, String recommendation, String disclaimer) {
    }

    public static LifecycleResponses of(LifecycleAssessment assessment) {
        return new LifecycleResponses(
                assessment.getId(),
                assessment.getProductId(),
                assessment.getRepairRequestId(),
                assessment.getConditionScore(),
                assessment.getAgeYears(),
                assessment.getCurrency(),
                assessment.getCreatedAt(),
                assessment.getOptions().stream()
                        .sorted(java.util.Comparator.comparingInt(LifecycleOption::getRank))
                        .map(LifecycleResponses::optionOf)
                        .toList(),
                new Explanation(
                        assessment.getExplanationSummary(),
                        assessment.getExplanationRecommendation(),
                        assessment.getExplanationDisclaimer()));
    }

    private static Option optionOf(LifecycleOption option) {
        return new Option(
                option.getId(),
                option.getType(),
                option.getRank(),
                option.isFeasible(),
                option.getNetValue(),
                option.getExplanation());
    }
}
