package com.fixforward.lifecycle.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "lifecycle_assessments")
public class LifecycleAssessment {

    @Id
    private UUID id;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "repair_request_id")
    private UUID repairRequestId;

    @Column(name = "condition_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal conditionScore;

    @Column(name = "age_years", nullable = false, precision = 5, scale = 2)
    private BigDecimal ageYears;

    @Column(length = 3)
    private String currency;

    @Column(name = "repair_cost", precision = 12, scale = 2)
    private BigDecimal repairCost;

    @Column(name = "replacement_cost", precision = 12, scale = 2)
    private BigDecimal replacementCost;

    @Column(name = "sell_value", precision = 12, scale = 2)
    private BigDecimal sellValue;

    @Column(name = "exchange_credit", precision = 12, scale = 2)
    private BigDecimal exchangeCredit;

    @Column(name = "refurbishment_cost", precision = 12, scale = 2)
    private BigDecimal refurbishmentCost;

    @Column(name = "refurbished_resale_value", precision = 12, scale = 2)
    private BigDecimal refurbishedResaleValue;

    @Column(name = "recycling_value", precision = 12, scale = 2)
    private BigDecimal recyclingValue;

    @Column(name = "parts_recovery_value", precision = 12, scale = 2)
    private BigDecimal partsRecoveryValue;

    @Column(name = "explanation_summary", columnDefinition = "text")
    private String explanationSummary;

    @Column(name = "explanation_recommendation", columnDefinition = "text")
    private String explanationRecommendation;

    @Column(name = "explanation_disclaimer", columnDefinition = "text")
    private String explanationDisclaimer;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<LifecycleOption> options = new ArrayList<>();

    protected LifecycleAssessment() {
    }

    public LifecycleAssessment(
            UUID productId,
            UUID customerId,
            UUID repairRequestId,
            BigDecimal conditionScore,
            BigDecimal ageYears,
            String currency,
            BigDecimal repairCost,
            BigDecimal replacementCost,
            BigDecimal sellValue,
            BigDecimal exchangeCredit,
            BigDecimal refurbishmentCost,
            BigDecimal refurbishedResaleValue,
            BigDecimal recyclingValue,
            BigDecimal partsRecoveryValue) {
        this.id = UUID.randomUUID();
        this.productId = productId;
        this.customerId = customerId;
        this.repairRequestId = repairRequestId;
        this.conditionScore = conditionScore;
        this.ageYears = ageYears;
        this.currency = currency;
        this.repairCost = repairCost;
        this.replacementCost = replacementCost;
        this.sellValue = sellValue;
        this.exchangeCredit = exchangeCredit;
        this.refurbishmentCost = refurbishmentCost;
        this.refurbishedResaleValue = refurbishedResaleValue;
        this.recyclingValue = recyclingValue;
        this.partsRecoveryValue = partsRecoveryValue;
        this.createdAt = Instant.now();
    }

    public void addOption(LifecycleOption option) {
        options.add(option);
        option.setAssessment(this);
    }

    public void setExplanation(String summary, String recommendation, String disclaimer) {
        this.explanationSummary = summary;
        this.explanationRecommendation = recommendation;
        this.explanationDisclaimer = disclaimer;
    }

    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public UUID getCustomerId() { return customerId; }
    public UUID getRepairRequestId() { return repairRequestId; }
    public BigDecimal getConditionScore() { return conditionScore; }
    public BigDecimal getAgeYears() { return ageYears; }
    public String getCurrency() { return currency; }
    public BigDecimal getRepairCost() { return repairCost; }
    public BigDecimal getReplacementCost() { return replacementCost; }
    public BigDecimal getSellValue() { return sellValue; }
    public BigDecimal getExchangeCredit() { return exchangeCredit; }
    public BigDecimal getRefurbishmentCost() { return refurbishmentCost; }
    public BigDecimal getRefurbishedResaleValue() { return refurbishedResaleValue; }
    public BigDecimal getRecyclingValue() { return recyclingValue; }
    public BigDecimal getPartsRecoveryValue() { return partsRecoveryValue; }
    public String getExplanationSummary() { return explanationSummary; }
    public String getExplanationRecommendation() { return explanationRecommendation; }
    public String getExplanationDisclaimer() { return explanationDisclaimer; }
    public Instant getCreatedAt() { return createdAt; }
    public List<LifecycleOption> getOptions() { return options; }
}
