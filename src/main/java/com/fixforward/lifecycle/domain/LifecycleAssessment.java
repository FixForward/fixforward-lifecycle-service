package com.fixforward.lifecycle.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "lifecycle_assessments")
public class LifecycleAssessment {
    @Id private UUID id;
    private UUID productId;
    private UUID customerId;
    private UUID repairRequestId;
    private BigDecimal conditionScore;
    private BigDecimal ageYears;
    private Instant createdAt;
    @Column(length = 3) private String currency;
    @Column(columnDefinition = "text") private String inputEvidence;

    @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<LifecycleOption> options = new ArrayList<>();

    protected LifecycleAssessment() {}

    public LifecycleAssessment(UUID productId, UUID customerId, UUID repairRequestId,
                               BigDecimal conditionScore, BigDecimal ageYears) {
        this(productId, customerId, repairRequestId, conditionScore, ageYears, null, null);
    }

    public LifecycleAssessment(UUID productId, UUID customerId, UUID repairRequestId,
                               BigDecimal conditionScore, BigDecimal ageYears,
                               String currency, String inputEvidence) {
        this.id = UUID.randomUUID();
        this.productId = productId;
        this.customerId = customerId;
        this.repairRequestId = repairRequestId;
        this.conditionScore = conditionScore;
        this.ageYears = ageYears;
        this.currency = currency;
        this.inputEvidence = inputEvidence;
        this.createdAt = Instant.now();
    }

    public void add(LifecycleOption option) {
        options.add(option);
        option.setAssessment(this);
    }

    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public UUID getCustomerId() { return customerId; }
    public BigDecimal getConditionScore() { return conditionScore; }
    public BigDecimal getAgeYears() { return ageYears; }
    public Instant getCreatedAt() { return createdAt; }
    public String getCurrency() { return currency; }
    public String getInputEvidence() { return inputEvidence; }
    public List<LifecycleOption> getOptions() { return options; }
}
