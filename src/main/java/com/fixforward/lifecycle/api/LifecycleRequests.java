package com.fixforward.lifecycle.api;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.util.UUID;

public final class LifecycleRequests {

    private LifecycleRequests() {
    }

    public record Create(
            @NotNull UUID productId,
            UUID repairRequestId,
            @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
            BigDecimal conditionScore,
            @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2)
            BigDecimal ageYears,
            @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
            @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal repairCost,
            @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal replacementCost,
            @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal sellValue,
            @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal exchangeCredit,
            @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal refurbishmentCost,
            @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal refurbishedResaleValue,
            @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal recyclingValue,
            @DecimalMin("0") @Digits(integer = 10, fraction = 2) BigDecimal partsRecoveryValue) {
    }
}
