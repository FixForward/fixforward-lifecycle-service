package com.fixforward.lifecycle.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "lifecycle_options")
public class LifecycleOption {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assessment_id", nullable = false)
    private LifecycleAssessment assessment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OptionType type;

    @Column(nullable = false)
    private boolean feasible;

    @Column(name = "net_value", nullable = false, precision = 12, scale = 2)
    private BigDecimal netValue;

    @Column(name = "rank_no", nullable = false)
    private int rank;

    @Column(nullable = false, length = 2000)
    private String explanation;

    protected LifecycleOption() {
    }

    public LifecycleOption(OptionType type, boolean feasible, BigDecimal netValue, int rank, String explanation) {
        this.id = UUID.randomUUID();
        this.type = type;
        this.feasible = feasible;
        this.netValue = netValue;
        this.rank = rank;
        this.explanation = explanation;
    }

    public void setAssessment(LifecycleAssessment assessment) {
        this.assessment = assessment;
    }

    public void setRank(int rank) {
        this.rank = rank;
    }

    public UUID getId() { return id; }
    public OptionType getType() { return type; }
    public boolean isFeasible() { return feasible; }
    public BigDecimal getNetValue() { return netValue; }
    public int getRank() { return rank; }
    public String getExplanation() { return explanation; }
}
