package com.fixforward.lifecycle.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class LifecycleRequests {
    private LifecycleRequests() {}

    public record MoneyEvidence(
            @NotNull @DecimalMin("0.00") BigDecimal amount,
            @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
            @NotBlank String source,
            String sourceReference,
            @NotNull Instant observedAt) {}

    /**
     * Evidence and inspection facts supplied by trusted backend workflows.
     * Each financial amount must identify its source, currency and observation time.
     */
    public record Inputs(
            Boolean safeToContinue,
            Boolean criticalSafetyIssue,
            Boolean donationAccepted,
            String inspectionSource,
            String inspectionReference,
            Instant inspectionObservedAt,
            String donationAcceptanceSource,
            String donationAcceptanceReference,
            Instant donationAcceptanceObservedAt,
            @Valid MoneyEvidence repairEstimate,
            @Valid MoneyEvidence replacementPrice,
            @Valid MoneyEvidence sellOffer,
            @Valid MoneyEvidence sellFees,
            @Valid MoneyEvidence tradeInCredit,
            @Valid MoneyEvidence refurbishmentCost,
            @Valid MoneyEvidence expectedResaleValue,
            @Valid MoneyEvidence recyclingProceeds,
            @Valid MoneyEvidence recyclingCost,
            @Valid MoneyEvidence partsRecoveryValue,
            @Valid MoneyEvidence partsRecoveryCost) {}

    public record Create(
            @NotNull UUID productId,
            UUID customerId,
            UUID repairRequestId,
            @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal conditionScore,
            @NotNull @DecimalMin("0") BigDecimal ageYears,
            @Valid Inputs inputs) {

        /** Backwards-compatible constructor for existing internal tests/callers. */
        public Create(UUID productId, UUID customerId, UUID repairRequestId,
                      BigDecimal conditionScore, BigDecimal ageYears) {
            this(productId, customerId, repairRequestId, conditionScore, ageYears, null);
        }
    }
}
