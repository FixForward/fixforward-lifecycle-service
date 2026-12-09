package com.fixforward.lifecycle;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fixforward.lifecycle.client.LifecycleExplanationClient;
import com.fixforward.lifecycle.client.LifecycleExplanationRequest;
import com.fixforward.lifecycle.client.LifecycleExplanationResponse;
import com.fixforward.lifecycle.client.ProductOwnershipClient;
import com.fixforward.lifecycle.client.QuotationClient;
import com.fixforward.lifecycle.client.QuotationSnapshot;
import com.fixforward.lifecycle.repo.LifecycleAssessmentRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:lifecycle-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class LifecycleApiIntegrationTests {

    private static final UUID CUSTOMER_ID = UUID.fromString("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa");
    private static final UUID OTHER_CUSTOMER_ID = UUID.fromString("bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb");
    private static final UUID PRODUCT_ID = UUID.fromString("cccccccc-cccc-4ccc-8ccc-cccccccccccc");
    private static final UUID REPAIR_REQUEST_ID = UUID.fromString("dddddddd-dddd-4ddd-8ddd-dddddddddddd");

    @Autowired
    MockMvc mvc;

    @Autowired
    LifecycleAssessmentRepository repository;

    @MockitoBean
    ProductOwnershipClient productClient;

    @MockitoBean
    QuotationClient quotationClient;

    @MockitoBean
    LifecycleExplanationClient explanationClient;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        reset(productClient, quotationClient, explanationClient);
        when(explanationClient.explain(any())).thenReturn(
                new LifecycleExplanationResponse(
                        "Repair provides the highest estimated net value.",
                        "Consider repair based on the submitted estimate.",
                        "Advisory only."));
    }

    @Test
    void createsPersistsAndReadsCustomerOwnedAssessmentUsingVerifiedProductAndQuoteData() throws Exception {
        when(quotationClient.findForRepairRequest(eq(REPAIR_REQUEST_ID), eq("Bearer customer-token")))
                .thenReturn(List.of(
                        new QuotationSnapshot(UUID.randomUUID(), "CANCELLED", "EUR", new java.math.BigDecimal("5")),
                        new QuotationSnapshot(UUID.randomUUID(), "SUBMITTED", "USD", new java.math.BigDecimal("10")),
                        new QuotationSnapshot(UUID.randomUUID(), "SUBMITTED", "EUR", new java.math.BigDecimal("100"))));

        mvc.perform(post("/api/v1/lifecycle-assessments")
                        .with(customer(CUSTOMER_ID))
                        .contentType("application/json")
                        .content(createRequest()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.options.length()").value(8))
                .andExpect(jsonPath("$.options[0].type").value("REPAIR"))
                .andExpect(jsonPath("$.options[0].netValue").value(400.0))
                .andExpect(jsonPath("$.explanation.summary").value(
                        "Repair provides the highest estimated net value."));

        UUID assessmentId = repository.findAll().get(0).getId();
        verify(productClient).verifyOwnedProduct(PRODUCT_ID, "Bearer customer-token");
        verify(quotationClient).findForRepairRequest(REPAIR_REQUEST_ID, "Bearer customer-token");
        verify(explanationClient).explain(any(LifecycleExplanationRequest.class));

        mvc.perform(get("/api/v1/lifecycle-assessments/{id}", assessmentId)
                        .with(customer(CUSTOMER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(assessmentId.toString()))
                .andExpect(jsonPath("$.options[0].type").value("REPAIR"));

        mvc.perform(get("/api/v1/lifecycle-assessments")
                        .with(customer(CUSTOMER_ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mvc.perform(get("/api/v1/lifecycle-assessments/{id}", assessmentId)
                        .with(customer(OTHER_CUSTOMER_ID)))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidInputAndUnauthenticatedRequests() throws Exception {
        mvc.perform(get("/actuator/health/readiness"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/lifecycle-assessments")
                        .contentType("application/json")
                        .content(createRequest()))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/lifecycle-assessments")
                        .with(customer(CUSTOMER_ID))
                        .contentType("application/json")
                        .content("""
                                {"productId":"cccccccc-cccc-4ccc-8ccc-cccccccccccc","currency":"eu","conditionScore":101,"ageYears":-1}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void doesNotPersistAssessmentWhenAIExplanationFails() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI unavailable"))
                .when(explanationClient).explain(any());

        mvc.perform(post("/api/v1/lifecycle-assessments")
                        .with(customer(CUSTOMER_ID))
                        .contentType("application/json")
                        .content(createRequestWithoutRepairRequest()))
                .andExpect(status().isBadGateway());

        org.assertj.core.api.Assertions.assertThat(repository.count()).isZero();
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor customer(UUID userId) {
        return jwt().jwt(token -> token
                        .tokenValue("customer-token")
                        .claim("userId", userId.toString())
                        .claim("roles", List.of("ROLE_CUSTOMER")))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    private String createRequest() {
        return """
                {
                  "productId":"%s",
                  "repairRequestId":"%s",
                  "conditionScore":80,
                  "ageYears":2,
                  "currency":"EUR",
                  "replacementCost":500,
                  "sellValue":150,
                  "exchangeCredit":50,
                  "refurbishmentCost":100,
                  "refurbishedResaleValue":220,
                  "recyclingValue":20,
                  "partsRecoveryValue":40
                }
                """.formatted(PRODUCT_ID, REPAIR_REQUEST_ID);
    }

    private String createRequestWithoutRepairRequest() {
        return """
                {
                  "productId":"%s",
                  "conditionScore":80,
                  "ageYears":2,
                  "currency":"EUR",
                  "repairCost":100,
                  "replacementCost":500,
                  "sellValue":150,
                  "exchangeCredit":50,
                  "refurbishmentCost":100,
                  "refurbishedResaleValue":220,
                  "recyclingValue":20,
                  "partsRecoveryValue":40
                }
                """.formatted(PRODUCT_ID);
    }
}
