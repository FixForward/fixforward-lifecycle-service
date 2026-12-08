package com.fixforward.lifecycle.service;

import com.fixforward.lifecycle.api.LifecycleRequests;
import com.fixforward.lifecycle.api.LifecycleResponses;
import com.fixforward.lifecycle.domain.LifecycleAssessment;
import com.fixforward.lifecycle.domain.LifecycleOption;
import com.fixforward.lifecycle.domain.OptionType;
import com.fixforward.lifecycle.repo.LifecycleAssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class LifecycleService {
    private static final BigDecimal MIN_REPAIR_CONDITION = new BigDecimal("35");
    private static final BigDecimal MIN_CONTINUE_CONDITION = new BigDecimal("60");
    private static final BigDecimal MIN_DONATION_CONDITION = new BigDecimal("70");
    private final LifecycleAssessmentRepository repository;

    public LifecycleService(LifecycleAssessmentRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public LifecycleResponses create(LifecycleRequests.Create request) {
        LifecycleAssessment assessment = new LifecycleAssessment(
                request.productId(), request.customerId(), request.repairRequestId(),
                request.conditionScore(), request.ageYears());

        BigDecimal condition = request.conditionScore();
        BigDecimal age = request.ageYears();

        // Deterministic screening scores are comparative heuristics, not market prices.
        add(assessment, OptionType.REPAIR,
                condition.compareTo(MIN_REPAIR_CONDITION) >= 0,
                condition.multiply(new BigDecimal("0.65")).add(new BigDecimal("20")),
                "Repair screening is based on condition. A repair estimate and replacement cost are required for a financial decision.");
        add(assessment, OptionType.CONTINUE_USING,
                condition.compareTo(MIN_CONTINUE_CONDITION) >= 0,
                condition,
                "Continuing to use the product is screened as suitable at condition 60 or above; safety and maintenance status must be confirmed.");
        add(assessment, OptionType.REPLACE,
                age.compareTo(new BigDecimal("5")) >= 0,
                age.multiply(new BigDecimal("10")),
                "Replacement becomes more relevant as product age increases. Compare an actual replacement price with repair and maintenance costs.");
        add(assessment, OptionType.SELL,
                condition.compareTo(new BigDecimal("45")) >= 0,
                condition.multiply(new BigDecimal("0.55")),
                "Selling is screened for products in usable condition. No resale-market value is inferred.");
        add(assessment, OptionType.EXCHANGE,
                condition.compareTo(new BigDecimal("40")) >= 0,
                condition.multiply(new BigDecimal("0.50")),
                "Exchange is screened for a usable product. An actual trade-in offer is required to evaluate value.");
        add(assessment, OptionType.REFURBISH,
                condition.compareTo(new BigDecimal("25")) >= 0,
                condition.multiply(new BigDecimal("0.70")),
                "Refurbishment is screened for recoverable products. Refurbishment cost and expected resale value are required for financial justification.");
        add(assessment, OptionType.RESALE,
                condition.compareTo(new BigDecimal("50")) >= 0,
                condition.multiply(new BigDecimal("0.60")),
                "Resale is screened for products in usable condition. No market price is estimated.");
        add(assessment, OptionType.DONATE,
                condition.compareTo(MIN_DONATION_CONDITION) >= 0,
                condition,
                "Donation is screened only for products in good condition; electrical and product safety must be checked before donation.");
        add(assessment, OptionType.RECYCLE, true,
                BigDecimal.valueOf(100).subtract(condition),
                "Recycling remains an end-of-life option. Use an approved recycler and confirm local handling requirements.");
        add(assessment, OptionType.PARTS_RECOVERY,
                condition.compareTo(new BigDecimal("50")) < 0,
                BigDecimal.valueOf(100).subtract(condition).add(age),
                "Parts recovery is screened when overall condition is low; component-level inspection is required.");

        return LifecycleResponses.of(repository.save(assessment));
    }

    @Transactional(readOnly = true)
    public LifecycleResponses get(UUID id) {
        return LifecycleResponses.of(repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Assessment not found")));
    }

    @Transactional(readOnly = true)
    public LifecycleResponses getForCustomer(UUID id, UUID customerId) {
        return LifecycleResponses.of(repository.findByIdAndCustomerId(id, customerId)
                .orElseThrow(() -> new NoSuchElementException("Assessment not found")));
    }

    private void add(LifecycleAssessment assessment, OptionType type,
                     boolean feasible, BigDecimal rawScore, String explanation) {
        BigDecimal score = rawScore.max(BigDecimal.ZERO)
                .min(new BigDecimal("100")).setScale(2, RoundingMode.HALF_UP);
        assessment.add(new LifecycleOption(type, feasible, score, BigDecimal.ZERO, explanation));
    }
}
