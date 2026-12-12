package com.fixforward.lifecycle;

import com.fixforward.lifecycle.api.LifecycleRequests;
import com.fixforward.lifecycle.api.LifecycleResponses;
import com.fixforward.lifecycle.domain.CalculationStatus;
import com.fixforward.lifecycle.domain.LifecycleAssessment;
import com.fixforward.lifecycle.domain.OptionType;
import com.fixforward.lifecycle.repo.LifecycleAssessmentRepository;
import com.fixforward.lifecycle.service.LifecycleService;
import com.fixforward.lifecycle.service.QuotationClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.NoSuchElementException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LifecycleServiceTests {
    private LifecycleAssessmentRepository repository;
    private LifecycleService service;

    @BeforeEach
    void setUp() {
        repository = mock(LifecycleAssessmentRepository.class);
        when(repository.save(any(LifecycleAssessment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        service = new LifecycleService(repository);
    }

    @Test
    void calculatesAllTenOptionsAndRanksByEvidenceBasedNetValue() {
        LifecycleResponses response = service.create(request("72", "4", inputs(false)));

        assertThat(response.options()).hasSize(10);
        assertThat(response.options()).extracting(LifecycleResponses.Option::type)
                .containsExactlyInAnyOrder(
                        OptionType.REPAIR, OptionType.CONTINUE_USING, OptionType.REPLACE,
                        OptionType.SELL, OptionType.EXCHANGE, OptionType.REFURBISH,
                        OptionType.RESALE, OptionType.DONATE, OptionType.RECYCLE,
                        OptionType.PARTS_RECOVERY);

        assertThat(option(response, OptionType.REPAIR).estimatedValue()).isEqualByComparingTo("7500.00");
        assertThat(option(response, OptionType.SELL).estimatedValue()).isEqualByComparingTo("2800.00");
        assertThat(option(response, OptionType.EXCHANGE).estimatedValue()).isEqualByComparingTo("1500.00");
        assertThat(option(response, OptionType.REFURBISH).estimatedValue()).isEqualByComparingTo("3500.00");
        assertThat(option(response, OptionType.RESALE).estimatedValue()).isEqualByComparingTo("4500.00");
        assertThat(option(response, OptionType.RECYCLE).estimatedValue()).isEqualByComparingTo("100.00");
        assertThat(option(response, OptionType.PARTS_RECOVERY).estimatedValue()).isEqualByComparingTo("900.00");

        assertThat(option(response, OptionType.REPAIR).rank()).isEqualTo(1);
        assertThat(option(response, OptionType.RESALE).rank()).isEqualTo(2);
        assertThat(option(response, OptionType.REFURBISH).rank()).isEqualTo(3);
        assertThat(option(response, OptionType.REPLACE).rank()).isEqualTo(8);
        assertThat(option(response, OptionType.CONTINUE_USING).calculationStatus())
                .isEqualTo(CalculationStatus.NON_FINANCIAL);
        assertThat(response.currency()).isEqualTo("INR");
        verify(repository).save(any(LifecycleAssessment.class));
    }

    @Test
    void usesAcceptedQuotationAsRepairCostEvidenceForLinkedRepairRequest() {
        UUID repairRequestId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        QuotationClient quotationClient = mock(QuotationClient.class);
        when(quotationClient.findAcceptedRepairEstimate(repairRequestId, "customer-token"))
                .thenReturn(java.util.Optional.of(new QuotationClient.LifecycleRepairEstimate(
                        quotationId, new BigDecimal("2000.00"), "INR",
                        Instant.parse("2026-12-12T08:00:00Z"))));
        LifecycleService integratedService = new LifecycleService(
                repository, new com.fixforward.lifecycle.service.LifecycleCalculationEngine(), quotationClient);
        LifecycleRequests.Inputs inputs = new LifecycleRequests.Inputs(
                false, false, false, null, null, null,
                null, null, null, null, money("10000"),
                null, null, null, null, null, null, null, null, null);

        LifecycleRequests.Create request = new LifecycleRequests.Create(
                UUID.randomUUID(), UUID.randomUUID(), repairRequestId,
                new BigDecimal("70"), new BigDecimal("3"), inputs);

        LifecycleResponses response = integratedService.create(request, "customer-token");

        assertThat(option(response, OptionType.REPAIR).estimatedValue())
                .isEqualByComparingTo("8000.00");
        verify(quotationClient).findAcceptedRepairEstimate(repairRequestId, "customer-token");
    }

    @Test
    void doesNotInventFinancialValuesWhenEvidenceIsMissing() {
        LifecycleResponses response = service.create(request("34.99", "1", null));

        assertThat(response.options()).hasSize(10);
        assertThat(response.options()).filteredOn(o ->
                o.type() != OptionType.CONTINUE_USING && o.type() != OptionType.DONATE
                        && o.type() != OptionType.SELL && o.type() != OptionType.EXCHANGE
                        && o.type() != OptionType.RESALE
                        && o.calculationStatus() == CalculationStatus.INSUFFICIENT_DATA)
                .allSatisfy(o -> {
                    assertThat(o.feasible()).isFalse();
                    assertThat(o.estimatedValue()).isNull();
                    assertThat(o.rank()).isNull();
                    assertThat(o.explanation()).contains("Insufficient sourced financial data");
                });
        assertThat(option(response, OptionType.CONTINUE_USING).calculationStatus())
                .isEqualTo(CalculationStatus.INSUFFICIENT_DATA);
        assertThat(option(response, OptionType.DONATE).calculationStatus())
                .isEqualTo(CalculationStatus.INSUFFICIENT_DATA);
        for (OptionType type : new OptionType[]{OptionType.SELL, OptionType.EXCHANGE, OptionType.RESALE}) {
            assertThat(option(response, type).calculationStatus())
                    .isEqualTo(CalculationStatus.INSUFFICIENT_DATA);
            assertThat(option(response, type).explanation())
                    .contains("inspection safety clearance");
        }
    }

    @Test
    void criticalSafetyIssueBlocksContinueSellExchangeResaleAndDonation() {
        LifecycleRequests.Inputs unsafe = new LifecycleRequests.Inputs(
                false, true, true,
                "qualified inspection provider", "inspection-unsafe-1", Instant.now(),
                "receiving charity", "donation-acceptance-1", Instant.now(),
                money("2500"), money("10000"), money("3000"), money("200"),
                money("1500"), money("1000"), money("4500"),
                money("200"), money("100"), money("1200"), money("300"));
        LifecycleResponses response = service.create(request("80", "2", unsafe));

        for (OptionType type : new OptionType[]{OptionType.CONTINUE_USING, OptionType.DONATE,
                OptionType.SELL, OptionType.EXCHANGE, OptionType.RESALE}) {
            assertThat(option(response, type).calculationStatus())
                    .isEqualTo(CalculationStatus.BLOCKED_FOR_SAFETY);
            assertThat(option(response, type).feasible()).isFalse();
        }
        assertThat(option(response, OptionType.REPAIR).feasible()).isTrue();
        assertThat(option(response, OptionType.REFURBISH).feasible()).isTrue();
    }

    @Test
    void rejectsMixedCurrenciesRatherThanComparingIncomparableAmounts() {
        LifecycleRequests.Inputs mixed = new LifecycleRequests.Inputs(
                true, false, false,
                "qualified inspection provider", "inspection-mixed-1", Instant.now(),
                null, null, null,
                money("2500"), new LifecycleRequests.MoneyEvidence(
                    new BigDecimal("10000"), "USD", "supplier quote", "replacement-1", Instant.now()),
                null, null, null, null, null, null, null, null, null);
        assertThatThrownBy(() -> service.create(request("70", "3", mixed)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("same currency");
        verify(repository, never()).save(any(LifecycleAssessment.class));
    }

    @Test
    void retrievesAssessmentOnlyForItsOwningCustomer() {
        UUID assessmentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        when(repository.findByIdAndCustomerId(assessmentId, customerId))
                .thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.getForCustomer(assessmentId, customerId))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("Assessment not found");
        verify(repository).findByIdAndCustomerId(assessmentId, customerId);
    }

    @Test
    void returnsNotFoundForUnknownAssessment() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.get(id))
                .isInstanceOf(NoSuchElementException.class)
                .hasMessage("Assessment not found");
    }

    private LifecycleRequests.Create request(String condition, String age, LifecycleRequests.Inputs inputs) {
        return new LifecycleRequests.Create(UUID.randomUUID(), UUID.randomUUID(), null,
                new BigDecimal(condition), new BigDecimal(age), inputs);
    }

    private LifecycleRequests.Inputs inputs(boolean criticalSafetyIssue) {
        return new LifecycleRequests.Inputs(
                true, criticalSafetyIssue, true,
                "qualified inspection provider", "inspection-1", Instant.now(),
                "receiving charity", "donation-acceptance-1", Instant.now(),
                money("2500"), money("10000"), money("3000"), money("200"),
                money("1500"), money("1000"), money("4500"),
                money("200"), money("100"), money("1200"), money("300"));
    }

    private LifecycleRequests.MoneyEvidence money(String amount) {
        return new LifecycleRequests.MoneyEvidence(new BigDecimal(amount), "INR",
                "verified provider or market quote", "evidence-" + amount, Instant.now());
    }

    private LifecycleResponses.Option option(LifecycleResponses response, OptionType type) {
        return response.options().stream().filter(value -> value.type() == type)
                .findFirst().orElseThrow();
    }
}
