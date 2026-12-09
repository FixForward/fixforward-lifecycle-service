package com.fixforward.lifecycle.service;

import com.fixforward.lifecycle.api.LifecycleRequests;
import com.fixforward.lifecycle.api.LifecycleResponses;
import com.fixforward.lifecycle.client.LifecycleExplanationClient;
import com.fixforward.lifecycle.client.LifecycleExplanationRequest;
import com.fixforward.lifecycle.client.LifecycleExplanationResponse;
import com.fixforward.lifecycle.client.ProductOwnershipClient;
import com.fixforward.lifecycle.client.QuotationClient;
import com.fixforward.lifecycle.client.QuotationSnapshot;
import com.fixforward.lifecycle.domain.LifecycleAssessment;
import com.fixforward.lifecycle.repo.LifecycleAssessmentRepository;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LifecycleService {

    private final LifecycleAssessmentRepository repository;
    private final ProductOwnershipClient productClient;
    private final QuotationClient quotationClient;
    private final LifecycleExplanationClient explanationClient;
    private final LifecycleDecisionEngine decisionEngine;

    public LifecycleService(
            LifecycleAssessmentRepository repository,
            ProductOwnershipClient productClient,
            QuotationClient quotationClient,
            LifecycleExplanationClient explanationClient,
            LifecycleDecisionEngine decisionEngine) {
        this.repository = repository;
        this.productClient = productClient;
        this.quotationClient = quotationClient;
        this.explanationClient = explanationClient;
        this.decisionEngine = decisionEngine;
    }

    public LifecycleResponses create(
            LifecycleRequests.Create request,
            UUID customerId,
            String authorizationHeader) {
        if (request.repairRequestId() != null && request.repairCost() != null) {
            throw new IllegalArgumentException(
                    "Do not provide repairCost with repairRequestId; repair cost is sourced from submitted quotations.");
        }
        if ((request.refurbishmentCost() == null) != (request.refurbishedResaleValue() == null)
                && request.refurbishedResaleValue() != null) {
            throw new IllegalArgumentException(
                    "refurbishmentCost is required when refurbishedResaleValue is supplied.");
        }

        productClient.verifyOwnedProduct(request.productId(), authorizationHeader);
        BigDecimal repairCost = request.repairCost();
        if (request.repairRequestId() != null) {
            repairCost = quotationClient.findForRepairRequest(
                            request.repairRequestId(), authorizationHeader).stream()
                    .filter(quotation -> "SUBMITTED".equals(quotation.status()))
                    .filter(quotation -> request.currency().equals(quotation.currency()))
                    .map(QuotationSnapshot::total)
                    .filter(value -> value != null && value.signum() >= 0)
                    .min(Comparator.naturalOrder())
                    .orElse(null);
        }

        LifecycleAssessment assessment = new LifecycleAssessment(
                request.productId(),
                customerId,
                request.repairRequestId(),
                request.conditionScore(),
                request.ageYears(),
                request.currency(),
                repairCost,
                request.replacementCost(),
                request.sellValue(),
                request.exchangeCredit(),
                request.refurbishmentCost(),
                request.refurbishedResaleValue(),
                request.recyclingValue(),
                request.partsRecoveryValue());
        decisionEngine.evaluate(request, repairCost).forEach(assessment::addOption);

        LifecycleExplanationRequest explanationRequest = new LifecycleExplanationRequest(
                assessment.getId(),
                assessment.getProductId(),
                assessment.getConditionScore(),
                assessment.getAgeYears(),
                assessment.getCurrency(),
                assessment.getOptions().stream()
                        .map(option -> new LifecycleExplanationRequest.Option(
                                option.getType(),
                                option.getRank(),
                                option.isFeasible(),
                                option.getNetValue(),
                                option.getExplanation()))
                        .toList());
        LifecycleExplanationResponse explanation = explanationClient.explain(explanationRequest);
        assessment.setExplanation(
                explanation.summary(), explanation.recommendation(), explanation.disclaimer());
        return LifecycleResponses.of(repository.save(assessment));
    }

    public LifecycleResponses get(UUID id, UUID customerId) {
        return repository.findByIdAndCustomerId(id, customerId)
                .map(LifecycleResponses::of)
                .orElseThrow(() -> new NoSuchElementException("Lifecycle assessment not found."));
    }

    public List<LifecycleResponses> list(UUID customerId) {
        return repository.findByCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(LifecycleResponses::of)
                .toList();
    }
}
