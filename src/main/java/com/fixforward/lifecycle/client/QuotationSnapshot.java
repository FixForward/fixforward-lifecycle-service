package com.fixforward.lifecycle.client;

import java.math.BigDecimal;
import java.util.UUID;

public record QuotationSnapshot(
        UUID id,
        String status,
        String currency,
        BigDecimal total) {
}
