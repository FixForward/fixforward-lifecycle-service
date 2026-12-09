package com.fixforward.lifecycle.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "lifecycle.rules")
public record LifecycleRuleProperties(
        BigDecimal minimumRepairCondition,
        BigDecimal maximumRepairToReplacementRatio,
        BigDecimal minimumSellCondition,
        BigDecimal minimumExchangeCondition,
        BigDecimal minimumRefurbishCondition,
        BigDecimal minimumResaleCondition,
        BigDecimal maximumPartsRecoveryCondition) {
}
