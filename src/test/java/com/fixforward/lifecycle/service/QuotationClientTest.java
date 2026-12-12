package com.fixforward.lifecycle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class QuotationClientTest {
    private MockRestServiceServer server;
    private QuotationClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new QuotationClient(builder, "http://quotation.test");
    }

    @Test
    void forwardsCustomerTokenAndReturnsAcceptedQuotationAsRepairEvidence() {
        UUID repairRequestId = UUID.randomUUID();
        UUID quotationId = UUID.randomUUID();
        String token = "customer.signed.token";
        server.expect(requestTo("http://quotation.test/api/v1/quotations?repairRequestId=" + repairRequestId))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess("""
                        [{
                          "id":"%s",
                          "status":"ACCEPTED",
                          "currency":"INR",
                          "total":2450.00,
                          "createdAt":"2026-12-12T08:00:00Z"
                        }]
                        """.formatted(quotationId), org.springframework.http.MediaType.APPLICATION_JSON));

        var result = client.findAcceptedRepairEstimate(repairRequestId, token);

        assertThat(result).isPresent();
        assertThat(result.get().quotationId()).isEqualTo(quotationId);
        assertThat(result.get().amount()).isEqualByComparingTo("2450.00");
        assertThat(result.get().currency()).isEqualTo("INR");
        server.verify();
    }

    @Test
    void ignoresSubmittedButNotAcceptedQuotations() {
        UUID repairRequestId = UUID.randomUUID();
        server.expect(requestTo("http://quotation.test/api/v1/quotations?repairRequestId=" + repairRequestId))
                .andRespond(withSuccess("""
                        [{"id":"%s","status":"SUBMITTED","currency":"INR","total":2450.00,
                          "createdAt":"2026-12-12T08:00:00Z"}]
                        """.formatted(UUID.randomUUID()), org.springframework.http.MediaType.APPLICATION_JSON));

        assertThat(client.findAcceptedRepairEstimate(repairRequestId, "token")).isEmpty();
        server.verify();
    }

    @Test
    void rejectsMultipleAcceptedQuotationsAsAmbiguous() {
        UUID repairRequestId = UUID.randomUUID();
        server.expect(requestTo("http://quotation.test/api/v1/quotations?repairRequestId=" + repairRequestId))
                .andRespond(withSuccess("""
                        [
                          {"id":"%s","status":"ACCEPTED","currency":"INR","total":2000.00,
                           "createdAt":"2026-12-12T08:00:00Z"},
                          {"id":"%s","status":"ACCEPTED","currency":"INR","total":2500.00,
                           "createdAt":"2026-12-12T08:01:00Z"}
                        ]
                        """.formatted(UUID.randomUUID(), UUID.randomUUID()),
                        org.springframework.http.MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.findAcceptedRepairEstimate(repairRequestId, "token"))
                .isInstanceOf(QuotationClient.QuotationServiceException.class)
                .hasMessageContaining("More than one accepted quotation");
        server.verify();
    }

    @Test
    void failsClosedWhenAcceptedQuotationHasNoAmountOrCurrency() {
        UUID repairRequestId = UUID.randomUUID();
        server.expect(requestTo("http://quotation.test/api/v1/quotations?repairRequestId=" + repairRequestId))
                .andRespond(withSuccess("""
                        [{"id":"%s","status":"ACCEPTED","currency":null,"total":null,
                          "createdAt":"2026-12-12T08:00:00Z"}]
                        """.formatted(UUID.randomUUID()),
                        org.springframework.http.MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.findAcceptedRepairEstimate(repairRequestId, "token"))
                .isInstanceOf(QuotationClient.QuotationServiceException.class)
                .hasMessageContaining("missing required repair-cost evidence");
        server.verify();
    }

    @Test
    void failsClosedWhenQuotationServiceRejectsLookup() {
        UUID repairRequestId = UUID.randomUUID();
        server.expect(requestTo("http://quotation.test/api/v1/quotations?repairRequestId=" + repairRequestId))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> client.findAcceptedRepairEstimate(repairRequestId, "token"))
                .isInstanceOf(QuotationClient.QuotationServiceException.class)
                .satisfies(error -> assertThat(
                        ((QuotationClient.QuotationServiceException) error).getStatus()).isEqualTo(403));
        server.verify();
    }
}
