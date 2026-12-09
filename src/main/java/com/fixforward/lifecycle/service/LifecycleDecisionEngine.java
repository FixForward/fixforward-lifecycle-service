package com.fixforward.lifecycle.service;

import com.fixforward.lifecycle.api.LifecycleRequests;
import com.fixforward.lifecycle.config.LifecycleRuleProperties;
import com.fixforward.lifecycle.domain.LifecycleOption;
import com.fixforward.lifecycle.domain.OptionType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class LifecycleDecisionEngine {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final LifecycleRuleProperties rules;

    public LifecycleDecisionEngine(LifecycleRuleProperties rules) {
        this.rules = rules;
    }

    public List<LifecycleOption> evaluate(LifecycleRequests.Create request, BigDecimal actualRepairCost) {
        BigDecimal condition = request.conditionScore();
        BigDecimal replacementCost = request.replacementCost();
        List<Evaluation> evaluations = new ArrayList<>();

        BigDecimal repairCost = actualRepairCost;
        boolean repairFeasible = repairCost != null
                && replacementCost != null
                && condition.compareTo(rules.minimumRepairCondition()) >= 0
                && repairCost.compareTo(replacementCost.multiply(rules.maximumRepairToReplacementRatio())) <= 0;
        BigDecimal repairValue = repairFeasible ? replacementCost.subtract(repairCost) : ZERO;
        evaluations.add(new Evaluation(OptionType.REPAIR, repairFeasible, repairValue,
                repairExplanation(repairCost, replacementCost, condition)));

        boolean replacementFeasible = replacementCost != null;
        evaluations.add(new Evaluation(OptionType.REPLACE, replacementFeasible,
                replacementFeasible ? replacementCost.negate() : ZERO,
                replacementFeasible
                        ? "Estimated net value is the replacement cost as a customer expense."
                        : "A replacement cost was not supplied."));

        boolean sellFeasible = request.sellValue() != null
                && condition.compareTo(rules.minimumSellCondition()) >= 0;
        evaluations.add(new Evaluation(OptionType.SELL, sellFeasible,
                sellFeasible ? request.sellValue() : ZERO,
                sellFeasible
                        ? "Estimated net value uses the supplied as-is selling value."
                        : "Selling requires an as-is value and the configured minimum condition."));

        boolean exchangeFeasible = request.exchangeCredit() != null && replacementCost != null
                && condition.compareTo(rules.minimumExchangeCondition()) >= 0;
        BigDecimal exchangeValue = exchangeFeasible
                ? request.exchangeCredit().subtract(replacementCost)
                : ZERO;
        evaluations.add(new Evaluation(OptionType.EXCHANGE, exchangeFeasible, exchangeValue,
                exchangeFeasible
                        ? "Estimated net value is exchange credit minus replacement cost."
                        : "Exchange requires an exchange credit, replacement cost and the configured minimum condition."));

        boolean refurbishFeasible = request.refurbishmentCost() != null
                && condition.compareTo(rules.minimumRefurbishCondition()) >= 0;
        evaluations.add(new Evaluation(OptionType.REFURBISH, refurbishFeasible,
                refurbishFeasible ? request.refurbishmentCost().negate() : ZERO,
                refurbishFeasible
                        ? "Estimated net value is the supplied refurbishment cost as a customer expense."
                        : "Refurbishment requires a supplied cost and the configured minimum condition."));

        boolean resaleFeasible = request.refurbishmentCost() != null
                && request.refurbishedResaleValue() != null
                && condition.compareTo(rules.minimumResaleCondition()) >= 0;
        BigDecimal resaleValue = resaleFeasible
                ? request.refurbishedResaleValue().subtract(request.refurbishmentCost())
                : ZERO;
        evaluations.add(new Evaluation(OptionType.RESALE, resaleFeasible, resaleValue,
                resaleFeasible
                        ? "Estimated net value is refurbished resale value minus refurbishment cost."
                        : "Resale requires both supplied refurbishment and resale values, plus the configured minimum condition."));

        BigDecimal recyclingValue = request.recyclingValue() == null
                ? ZERO
                : money(request.recyclingValue());
        evaluations.add(new Evaluation(OptionType.RECYCLE, true, recyclingValue,
                request.recyclingValue() == null
                        ? "Recycling is available; no recovery value was supplied, so its net value is zero."
                        : "Estimated net value uses the supplied recycling recovery value."));

        boolean partsFeasible = request.partsRecoveryValue() != null
                && condition.compareTo(rules.maximumPartsRecoveryCondition()) <= 0;
        evaluations.add(new Evaluation(OptionType.PARTS_RECOVERY, partsFeasible,
                partsFeasible ? request.partsRecoveryValue() : ZERO,
                partsFeasible
                        ? "Estimated net value uses the supplied parts recovery value."
                        : "Parts recovery requires a supplied recovery value and condition at or below the configured maximum."));

        evaluations.sort(Comparator
                .comparing(Evaluation::feasible).reversed()
                .thenComparing(Evaluation::netValue, Comparator.reverseOrder())
                .thenComparing(evaluation -> evaluation.type().ordinal()));

        List<LifecycleOption> options = new ArrayList<>(evaluations.size());
        for (int index = 0; index < evaluations.size(); index++) {
            Evaluation evaluation = evaluations.get(index);
            options.add(new LifecycleOption(
                    evaluation.type(),
                    evaluation.feasible(),
                    money(evaluation.netValue()),
                    index + 1,
                    evaluation.explanation()));
        }
        return options;
    }

    private String repairExplanation(
            BigDecimal repairCost, BigDecimal replacementCost, BigDecimal condition) {
        if (repairCost == null || replacementCost == null) {
            return "Repair requires a repair cost and replacement cost; repair cost comes from the matching quotation when supplied.";
        }
        if (condition.compareTo(rules.minimumRepairCondition()) < 0) {
            return "Repair is infeasible because condition is below the configured minimum.";
        }
        if (repairCost.compareTo(replacementCost.multiply(rules.maximumRepairToReplacementRatio())) > 0) {
            return "Repair is infeasible because its cost exceeds the configured share of replacement cost.";
        }
        return "Estimated net value is replacement cost avoided minus repair cost.";
    }

    private BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private record Evaluation(
            OptionType type,
            boolean feasible,
            BigDecimal netValue,
            String explanation) {
    }
}
