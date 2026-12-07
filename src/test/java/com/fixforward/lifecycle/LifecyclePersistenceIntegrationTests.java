package com.fixforward.lifecycle;

import com.fixforward.lifecycle.api.LifecycleRequests;
import com.fixforward.lifecycle.api.LifecycleResponses;
import com.fixforward.lifecycle.domain.LifecycleAssessment;
import com.fixforward.lifecycle.repo.LifecycleAssessmentRepository;
import com.fixforward.lifecycle.service.LifecycleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class LifecyclePersistenceIntegrationTests {
    @Autowired private LifecycleService service;
    @Autowired private LifecycleAssessmentRepository repository;

    @Test
    void persistsAssessmentAndItsCompleteRankedOptionSet() {
        LifecycleResponses created = service.create(new LifecycleRequests.Create(
                UUID.randomUUID(), UUID.randomUUID(), null,
                new BigDecimal("78"), new BigDecimal("3")));

        LifecycleAssessment persisted = repository.findById(created.id()).orElseThrow();

        assertThat(persisted.getOptions()).hasSize(10);
        assertThat(persisted.getProductId()).isEqualTo(created.productId());
        assertThat(persisted.getOptions()).allSatisfy(option ->
                assertThat(option.getExplanation()).isNotBlank());
        assertThat(service.get(created.id()).options()).hasSize(10);
    }
}
