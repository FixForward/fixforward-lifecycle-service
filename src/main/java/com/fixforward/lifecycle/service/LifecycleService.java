package com.fixforward.lifecycle.service;

import com.fixforward.lifecycle.api.LifecycleRequests;
import com.fixforward.lifecycle.api.LifecycleResponses;
import com.fixforward.lifecycle.domain.LifecycleAssessment;
import com.fixforward.lifecycle.domain.LifecycleOption;
import com.fixforward.lifecycle.repo.LifecycleAssessmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class LifecycleService {
    private final LifecycleAssessmentRepository repository;
    private final LifecycleCalculationEngine calculationEngine;
    private final QuotationClient quotationClient;

    public LifecycleService(LifecycleAssessmentRepository repository) {
        this(repository, new LifecycleCalculationEngine(), null);
    }

    public LifecycleService(LifecycleAssessmentRepository repository,
                            LifecycleCalculationEngine calculationEngine) {
        this(repository, calculationEngine, null);
    }

    @Autowired
    public LifecycleService(LifecycleAssessmentRepository repository,
                            LifecycleCalculationEngine calculationEngine,
                            QuotationClient quotationClient) {
        this.repository = repository;
        this.calculationEngine = calculationEngine;
        this.quotationClient = quotationClient;
    }

    @Transactional
    public LifecycleResponses create(LifecycleRequests.Create request) {
        return create(request, null);
    }

    @Transactional
    public LifecycleResponses create(LifecycleRequests.Create request, String bearerToken) {
        request = enrichWithAcceptedQuotation(request, bearerToken);
        String currency = request.inputs() == null ? null
                : request.inputs().replacementPrice() != null
                    ? request.inputs().replacementPrice().currency()
                    : firstCurrency(request.inputs());

        String evidenceSnapshot = request.inputs() == null
                ? "No sourced financial or inspection evidence supplied."
                : request.inputs().toString();

        LifecycleAssessment assessment = new LifecycleAssessment(
                request.productId(), request.customerId(), request.repairRequestId(),
                request.conditionScore(), request.ageYears(), currency, evidenceSnapshot);

        calculationEngine.calculate(request).forEach(result ->
                assessment.add(new LifecycleOption(
                        result.type(),
                        result.feasible(),
                        result.score(),
                        result.netValue(),
                        result.explanation(),
                        result.status(),
                        result.rank())));

        return LifecycleResponses.of(repository.save(assessment));
    }

    private String firstCurrency(LifecycleRequests.Inputs inputs) {
        return java.util.stream.Stream.of(
                inputs.repairEstimate(), inputs.sellOffer(), inputs.sellFees(),
                inputs.tradeInCredit(), inputs.refurbishmentCost(), inputs.expectedResaleValue(),
                inputs.recyclingProceeds(), inputs.recyclingCost(), inputs.partsRecoveryValue(),
                inputs.partsRecoveryCost())
                .filter(java.util.Objects::nonNull)
                .map(LifecycleRequests.MoneyEvidence::currency)
                .findFirst().orElse(null);
    }


    private LifecycleRequests.Create enrichWithAcceptedQuotation(
            LifecycleRequests.Create request, String bearerToken) {
        if (request.repairRequestId() == null || bearerToken == null || quotationClient == null) {
            return request;
        }

        var accepted = quotationClient.findAcceptedRepairEstimate(request.repairRequestId(), bearerToken);
        if (accepted.isEmpty()) {
            return request;
        }

        var quote = accepted.get();
        LifecycleRequests.Inputs current = request.inputs();
        LifecycleRequests.MoneyEvidence repairEstimate = new LifecycleRequests.MoneyEvidence(
                quote.amount(), quote.currency(), "Accepted Quotation Service quotation",
                quote.quotationId().toString(), quote.observedAt());
        LifecycleRequests.Inputs enriched = current == null
                ? new LifecycleRequests.Inputs(null, null, null, null, null, null,
                        null, null, null, repairEstimate, null, null, null, null,
                        null, null, null, null, null, null, null)
                : new LifecycleRequests.Inputs(
                        current.safeToContinue(), current.criticalSafetyIssue(), current.donationAccepted(),
                        current.inspectionSource(), current.inspectionReference(), current.inspectionObservedAt(),
                        current.donationAcceptanceSource(), current.donationAcceptanceReference(),
                        current.donationAcceptanceObservedAt(), repairEstimate,
                        current.replacementPrice(), current.sellOffer(), current.sellFees(),
                        current.tradeInCredit(), current.refurbishmentCost(), current.expectedResaleValue(),
                        current.recyclingProceeds(), current.recyclingCost(),
                        current.partsRecoveryValue(), current.partsRecoveryCost());

        return new LifecycleRequests.Create(request.productId(), request.customerId(),
                request.repairRequestId(), request.conditionScore(), request.ageYears(), enriched);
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
}
