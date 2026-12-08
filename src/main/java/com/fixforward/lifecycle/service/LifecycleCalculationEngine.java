package com.fixforward.lifecycle.service;

import com.fixforward.lifecycle.api.LifecycleRequests;
import com.fixforward.lifecycle.domain.CalculationStatus;
import com.fixforward.lifecycle.domain.OptionType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Deterministic lifecycle calculator. It never manufactures market prices:
 * financial options are ranked only when the caller supplies currency-tagged,
 * dated source evidence for every required input.
 */
@Component
public class LifecycleCalculationEngine {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    public record Result(
            OptionType type,
            boolean feasible,
            CalculationStatus status,
            BigDecimal score,
            BigDecimal netValue,
            Integer rank,
            String explanation) {}

    public List<Result> calculate(LifecycleRequests.Create request) {
        LifecycleRequests.Inputs inputs = request.inputs();
        if (inputs != null) {
            validateSingleCurrency(inputs);
        }

        Map<OptionType, Result> results = new EnumMap<>(OptionType.class);
        boolean safetyIssue = inputs != null && Boolean.TRUE.equals(inputs.criticalSafetyIssue());
        boolean inspectionVerified = inputs != null
                && inputs.inspectionSource() != null && !inputs.inspectionSource().isBlank()
                && inputs.inspectionReference() != null && !inputs.inspectionReference().isBlank()
                && inputs.inspectionObservedAt() != null;
        boolean safetyCleared = inspectionVerified
                && Boolean.FALSE.equals(inputs.criticalSafetyIssue());
        boolean safeToContinue = inspectionVerified && Boolean.TRUE.equals(inputs.safeToContinue());
        boolean donationEvidenceVerified = inputs != null
                && Boolean.TRUE.equals(inputs.donationAccepted())
                && inputs.donationAcceptanceSource() != null && !inputs.donationAcceptanceSource().isBlank()
                && inputs.donationAcceptanceReference() != null && !inputs.donationAcceptanceReference().isBlank()
                && inputs.donationAcceptanceObservedAt() != null;

        addNonFinancial(results, OptionType.CONTINUE_USING,
                safeToContinue && safetyCleared,
                safetyIssue
                        ? "Not recommended: the supplied inspection flags a critical safety issue."
                        : safeToContinue && safetyCleared
                            ? "Non-financial option: sourced inspection evidence confirms continued use is safe and no critical safety issue is present. No monetary saving is assumed."
                            : "Not evaluated: sourced inspection confirmation of safe use and no critical safety issue was not supplied.");

        addNonFinancial(results, OptionType.DONATE,
                donationEvidenceVerified && safetyCleared,
                safetyIssue
                        ? "Not recommended: a product with an unresolved critical safety issue must not be donated."
                        : donationEvidenceVerified && safetyCleared
                            ? "Non-financial option: a sourced receiving-organisation acceptance and inspection clearance are recorded. No monetary value is assumed."
                            : "Not evaluated: sourced receiving-organisation acceptance and explicit inspection clearance were not supplied.");

        addFinancial(results, OptionType.REPAIR,
                inputs == null ? null : inputs.repairEstimate(),
                inputs == null ? null : inputs.replacementPrice(),
                (repair, replacement) -> replacement.subtract(repair),
                "Net advantage = evidenced replacement price − evidenced repair estimate.",
                false);

        addFinancial(results, OptionType.REPLACE,
                inputs == null ? null : inputs.replacementPrice(),
                null,
                (replacement, ignored) -> ZERO,
                "Baseline option. An evidenced replacement price is required; net advantage versus replacing is zero.",
                false);

        addFinancial(results, OptionType.SELL,
                inputs == null ? null : inputs.sellOffer(),
                inputs == null ? null : inputs.sellFees(),
                (offer, fees) -> offer.subtract(fees),
                "Net proceeds = evidenced sale offer − evidenced selling fees.",
                safetyIssue, !safetyCleared && !safetyIssue, null);

        addFinancial(results, OptionType.EXCHANGE,
                inputs == null ? null : inputs.tradeInCredit(),
                null,
                (credit, ignored) -> credit,
                "Net trade-in benefit = evidenced trade-in credit. Replacement price is separately required to assess the replacement baseline.",
                safetyIssue, !safetyCleared && !safetyIssue,
                inputs == null ? null : inputs.replacementPrice());

        addFinancial(results, OptionType.REFURBISH,
                inputs == null ? null : inputs.expectedResaleValue(),
                inputs == null ? null : inputs.refurbishmentCost(),
                (resale, cost) -> resale.subtract(cost),
                "Net refurbishment outcome = evidenced expected resale value − evidenced refurbishment cost.",
                false);

        addFinancial(results, OptionType.RESALE,
                inputs == null ? null : inputs.expectedResaleValue(),
                null,
                (resale, ignored) -> resale,
                "Evidenced expected resale proceeds after any separately completed preparation; no preparation cost is inferred.",
                safetyIssue, !safetyCleared && !safetyIssue, null);

        addFinancial(results, OptionType.RECYCLE,
                inputs == null ? null : inputs.recyclingProceeds(),
                inputs == null ? null : inputs.recyclingCost(),
                (proceeds, cost) -> proceeds.subtract(cost),
                "Net recycling outcome = evidenced recycler proceeds/credit − evidenced collection or processing cost.",
                false);

        addFinancial(results, OptionType.PARTS_RECOVERY,
                inputs == null ? null : inputs.partsRecoveryValue(),
                inputs == null ? null : inputs.partsRecoveryCost(),
                (value, cost) -> value.subtract(cost),
                "Net parts recovery outcome = evidenced recoverable-parts value − evidenced recovery/processing cost.",
                false);

        return rank(results);
    }

    private void addNonFinancial(Map<OptionType, Result> results, OptionType type,
                                 boolean feasible, String explanation) {
        CalculationStatus status = feasible ? CalculationStatus.NON_FINANCIAL
                : explanation.startsWith("Not recommended")
                    ? CalculationStatus.BLOCKED_FOR_SAFETY
                    : CalculationStatus.INSUFFICIENT_DATA;
        results.put(type, new Result(type, feasible, status, null, null, null, explanation));
    }

    private void addFinancial(Map<OptionType, Result> results, OptionType type,
                              LifecycleRequests.MoneyEvidence primary,
                              LifecycleRequests.MoneyEvidence secondary,
                              NetValue calculation, String formula, boolean blockedForSafety) {
        addFinancial(results, type, primary, secondary, calculation, formula,
                blockedForSafety, false, null);
    }

    private void addFinancial(Map<OptionType, Result> results, OptionType type,
                              LifecycleRequests.MoneyEvidence primary,
                              LifecycleRequests.MoneyEvidence secondary,
                              NetValue calculation, String formula, boolean blockedForSafety,
                              LifecycleRequests.MoneyEvidence additionalRequired) {
        addFinancial(results, type, primary, secondary, calculation, formula,
                blockedForSafety, false, additionalRequired);
    }

    private void addFinancial(Map<OptionType, Result> results, OptionType type,
                              LifecycleRequests.MoneyEvidence primary,
                              LifecycleRequests.MoneyEvidence secondary,
                              NetValue calculation, String formula, boolean blockedForSafety,
                              boolean safetyUnverified,
                              LifecycleRequests.MoneyEvidence additionalRequired) {
        if (blockedForSafety) {
            results.put(type, new Result(type, false, CalculationStatus.BLOCKED_FOR_SAFETY,
                    null, null, null, "Not recommended: the supplied inspection flags a critical safety issue. " + formula));
            return;
        }
        if (safetyUnverified) {
            results.put(type, new Result(type, false, CalculationStatus.INSUFFICIENT_DATA,
                    null, null, null, "Not evaluated: sourced inspection safety clearance is required before transfer or resale. " + formula));
            return;
        }
        if (primary == null || (secondary == null && requiresSecondary(type))
                || (type == OptionType.EXCHANGE && additionalRequired == null)) {
            results.put(type, new Result(type, false, CalculationStatus.INSUFFICIENT_DATA,
                    null, null, null, "Insufficient sourced financial data. " + formula));
            return;
        }
        BigDecimal net = calculation.apply(primary.amount(), secondary == null ? ZERO : secondary.amount())
                .setScale(2, RoundingMode.HALF_UP);
        String evidence = " Evidence: " + evidence(primary)
                + (secondary == null ? "" : "; " + evidence(secondary))
                + (additionalRequired == null ? "" : "; " + evidence(additionalRequired));
        results.put(type, new Result(type, true, CalculationStatus.EVALUABLE,
                ZERO, net, null, formula + evidence));
    }

    private boolean requiresSecondary(OptionType type) {
        return type == OptionType.REPAIR || type == OptionType.SELL
                || type == OptionType.REFURBISH || type == OptionType.RECYCLE
                || type == OptionType.PARTS_RECOVERY;
    }

    private String evidence(LifecycleRequests.MoneyEvidence value) {
        return value.source() + (value.sourceReference() == null ? "" : " [" + value.sourceReference() + "]")
                + " observed " + value.observedAt();
    }

    private List<Result> rank(Map<OptionType, Result> options) {
        List<Result> financial = options.values().stream()
                .filter(r -> r.status() == CalculationStatus.EVALUABLE)
                .sorted(Comparator.comparing(Result::netValue).reversed()
                        .thenComparing(r -> r.type().name()))
                .toList();
        BigDecimal bestPositive = financial.stream().map(Result::netValue)
                .filter(v -> v.compareTo(ZERO) > 0).max(BigDecimal::compareTo).orElse(ZERO);
        Map<OptionType, Result> ranked = new EnumMap<>(OptionType.class);
        int position = 1;
        for (Result result : financial) {
            BigDecimal score = bestPositive.signum() <= 0 ? ZERO
                    : result.netValue().max(ZERO).multiply(HUNDRED)
                        .divide(bestPositive, 2, RoundingMode.HALF_UP);
            ranked.put(result.type(), new Result(result.type(), true, result.status(),
                    score, result.netValue(), position++, result.explanation()));
        }
        options.values().stream().filter(r -> r.status() != CalculationStatus.EVALUABLE)
                .forEach(r -> ranked.put(r.type(), r));
        return Stream.of(OptionType.values()).map(ranked::get).filter(Objects::nonNull).toList();
    }

    private void validateSingleCurrency(LifecycleRequests.Inputs inputs) {
        List<LifecycleRequests.MoneyEvidence> values = Stream.of(
                inputs.repairEstimate(), inputs.replacementPrice(), inputs.sellOffer(),
                inputs.sellFees(), inputs.tradeInCredit(), inputs.refurbishmentCost(),
                inputs.expectedResaleValue(), inputs.recyclingProceeds(), inputs.recyclingCost(),
                inputs.partsRecoveryValue(), inputs.partsRecoveryCost())
                .filter(Objects::nonNull).toList();
        if (values.stream().map(v -> v.currency().toUpperCase()).distinct().count() > 1) {
            throw new IllegalArgumentException("All financial inputs in an assessment must use the same currency");
        }
    }

    @FunctionalInterface
    private interface NetValue {
        BigDecimal apply(BigDecimal primary, BigDecimal secondary);
    }
}
