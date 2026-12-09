package com.fixforward.lifecycle;

import static org.assertj.core.api.Assertions.assertThat;

import com.fixforward.lifecycle.api.LifecycleRequests;
import com.fixforward.lifecycle.config.LifecycleRuleProperties;
import com.fixforward.lifecycle.domain.OptionType;
import com.fixforward.lifecycle.service.LifecycleDecisionEngine;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LifecycleDecisionEngineTests {

    private final LifecycleDecisionEngine engine = new LifecycleDecisionEngine(
            new LifecycleRuleProperties(
                    new BigDecimal("35"),
                    new BigDecimal("0.70"),
                    new BigDecimal("45"),
                    new BigDecimal("40"),
                    new BigDecimal("25"),
                    new BigDecimal("50"),
                    new BigDecimal("50")));

    @Test
    void ranksFeasibleOptionsByNetValueAndKeepsInfeasibleOptionsLast() {
        var request = new LifecycleRequests.Create(
                UUID.randomUUID(),
                null,
                new BigDecimal("80"),
                new BigDecimal("2"),
                "EUR",
                new BigDecimal("100"),
                new BigDecimal("500"),
                new BigDecimal("150"),
                new BigDecimal("50"),
                new BigDecimal("100"),
                new BigDecimal("220"),
                new BigDecimal("20"),
                new BigDecimal("40"));

        var options = engine.evaluate(request, request.repairCost());

        assertThat(options).extracting(option -> option.getType())
                .containsExactly(
                        OptionType.REPAIR,
                        OptionType.SELL,
                        OptionType.RESALE,
                        OptionType.RECYCLE,
                        OptionType.REFURBISH,
                        OptionType.EXCHANGE,
                        OptionType.REPLACE,
                        OptionType.PARTS_RECOVERY);
        assertThat(options).extracting(option -> option.getNetValue())
                .containsExactly(
                        new BigDecimal("400.00"),
                        new BigDecimal("150.00"),
                        new BigDecimal("120.00"),
                        new BigDecimal("20.00"),
                        new BigDecimal("-100.00"),
                        new BigDecimal("-450.00"),
                        new BigDecimal("-500.00"),
                        new BigDecimal("0.00"));
        assertThat(options.getLast().isFeasible()).isFalse();
    }

    @Test
    void includesBoundaryValuesAndAlwaysOffersRecycling() {
        var request = new LifecycleRequests.Create(
                UUID.randomUUID(),
                null,
                new BigDecimal("35"),
                BigDecimal.ZERO,
                "EUR",
                new BigDecimal("70"),
                new BigDecimal("100"),
                null,
                null,
                null,
                null,
                null,
                null);

        var options = engine.evaluate(request, request.repairCost());

        assertThat(options).filteredOn(option -> option.getType() == OptionType.REPAIR)
                .singleElement()
                .satisfies(option -> {
                    assertThat(option.isFeasible()).isTrue();
                    assertThat(option.getNetValue()).isEqualByComparingTo("30.00");
                });
        assertThat(options).filteredOn(option -> option.getType() == OptionType.RECYCLE)
                .singleElement()
                .satisfies(option -> {
                    assertThat(option.isFeasible()).isTrue();
                    assertThat(option.getNetValue()).isEqualByComparingTo("0.00");
                });
    }
}
