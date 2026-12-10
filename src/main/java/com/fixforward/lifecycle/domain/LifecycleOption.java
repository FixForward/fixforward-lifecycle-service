package com.fixforward.lifecycle.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "lifecycle_options")
public class LifecycleOption {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assessment_id")
    private LifecycleAssessment assessment;
    @Enumerated(EnumType.STRING) private OptionType type;
    private boolean feasible;
    private BigDecimal score;
    private BigDecimal estimatedValue;
    private String explanation;
    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_status", nullable = false)
    private CalculationStatus calculationStatus;
    @Column(name = "ranking_position")
    private Integer rank;

    protected LifecycleOption() {}

    public LifecycleOption(OptionType type, boolean feasible, BigDecimal score,
                           BigDecimal estimatedValue, String explanation) {
        this(type, feasible, score, estimatedValue, explanation,
                CalculationStatus.EVALUABLE, null);
    }

    public LifecycleOption(OptionType type, boolean feasible, BigDecimal score,
                           BigDecimal estimatedValue, String explanation,
                           CalculationStatus calculationStatus, Integer rank) {
        this.id = UUID.randomUUID();
        this.type = type;
        this.feasible = feasible;
        this.score = score;
        this.estimatedValue = estimatedValue;
        this.explanation = explanation;
        this.calculationStatus = calculationStatus;
        this.rank = rank;
    }

    public void setAssessment(LifecycleAssessment assessment) { this.assessment = assessment; }
    public UUID getId() { return id; }
    public OptionType getType() { return type; }
    public boolean isFeasible() { return feasible; }
    public BigDecimal getScore() { return score; }
    public BigDecimal getEstimatedValue() { return estimatedValue; }
    public String getExplanation() { return explanation; }
    public CalculationStatus getCalculationStatus() { return calculationStatus; }
    public Integer getRank() { return rank; }
}
