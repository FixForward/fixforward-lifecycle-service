package com.fixforward.lifecycle.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class LifecycleExplanationClientTest {
    private MockRestServiceServer server;
    private LifecycleExplanationClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new LifecycleExplanationClient(builder, "http://ai.test", "local-test-token");
    }

    @Test
    void postsAssessmentSnapshotWithInternalServiceToken() {
        UUID id = UUID.randomUUID();
        var request = new LifecycleExplanationClient.LifecycleAssessmentSnapshot(
                id, "INR", List.of(new LifecycleExplanationClient.OptionSnapshot(
                        "REPAIR", true, "EVALUABLE", 1, null, null, "Sourced repair evidence.")));

        server.expect(requestTo("http://ai.test/api/v1/lifecycle-explanations"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Service-Token", "local-test-token"))
                .andRespond(withSuccess("""
                        {
                          "summary":"The options have different evidence profiles.",
                          "optionExplanations":[{"type":"REPAIR","explanation":"Repair has sourced evidence."}],
                          "limitations":["Market demand has not been verified."],
                          "disclaimer":"Advisory only."
                        }
                        """, org.springframework.http.MediaType.APPLICATION_JSON));

        var response = client.explain(request);
        assertThat(response.summary()).contains("different evidence");
        assertThat(response.optionExplanations()).hasSize(1);
        server.verify();
    }

    @Test
    void failsClosedWhenInternalServiceTokenIsMissing() {
        var noTokenClient = new LifecycleExplanationClient(
                RestClient.builder(), "http://ai.test", " ");
        assertThatThrownBy(() -> noTokenClient.explain(
                new LifecycleExplanationClient.LifecycleAssessmentSnapshot(
                        UUID.randomUUID(), "INR", List.of())))
                .isInstanceOf(LifecycleExplanationClient.LifecycleExplanationException.class)
                .satisfies(error -> assertThat(
                        ((LifecycleExplanationClient.LifecycleExplanationException) error).getStatus())
                        .isEqualTo(503));
    }

    @Test
    void mapsAiServiceFailureToGatewayFailure() {
        server.expect(requestTo("http://ai.test/api/v1/lifecycle-explanations"))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY));
        assertThatThrownBy(() -> client.explain(
                new LifecycleExplanationClient.LifecycleAssessmentSnapshot(
                        UUID.randomUUID(), "INR", List.of())))
                .isInstanceOf(LifecycleExplanationClient.LifecycleExplanationException.class)
                .satisfies(error -> assertThat(
                        ((LifecycleExplanationClient.LifecycleExplanationException) error).getStatus())
                        .isEqualTo(502));
        server.verify();
    }
}
