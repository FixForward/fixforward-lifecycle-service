package com.fixforward.lifecycle;

import com.fixforward.lifecycle.api.LifecycleRequests;
import com.fixforward.lifecycle.api.LifecycleResponses;
import com.fixforward.lifecycle.domain.LifecycleAssessment;
import com.fixforward.lifecycle.domain.OptionType;
import com.fixforward.lifecycle.repo.LifecycleAssessmentRepository;
import com.fixforward.lifecycle.service.LifecycleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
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
    void createsAllTenLifecycleOptionsAndRanksByScore() {
        LifecycleResponses response = service.create(request("72", "4"));

        assertThat(response.options()).hasSize(10);
        assertThat(response.options()).extracting(LifecycleResponses.Option::type)
                .containsExactlyInAnyOrder(
                        OptionType.REPAIR, OptionType.CONTINUE_USING, OptionType.REPLACE,
                        OptionType.SELL, OptionType.EXCHANGE, OptionType.REFURBISH,
                        OptionType.RESALE, OptionType.DONATE, OptionType.RECYCLE,
                        OptionType.PARTS_RECOVERY);
        assertThat(response.options()).extracting(LifecycleResponses.Option::score)
                .isSortedAccordingTo((left, right) -> right.compareTo(left));
        verify(repository).save(any(LifecycleAssessment.class));
    }

    @Test
    void appliesConditionThresholdsAndAlwaysOffersRecycling() {
        LifecycleResponses response = service.create(request("34.99", "1"));

        assertThat(option(response, OptionType.REPAIR).feasible()).isFalse();
        assertThat(option(response, OptionType.CONTINUE_USING).feasible()).isFalse();
        assertThat(option(response, OptionType.DONATE).feasible()).isFalse();
        assertThat(option(response, OptionType.RECYCLE).feasible()).isTrue();
        assertThat(option(response, OptionType.PARTS_RECOVERY).feasible()).isTrue();
    }

    @Test
    void neverRepresentsHeuristicScoreAsMarketValue() {
        LifecycleResponses response = service.create(request("80", "2"));

        assertThat(response.options()).allSatisfy(option ->
                assertThat(option.estimatedValue()).isEqualByComparingTo(BigDecimal.ZERO));
        assertThat(response.options()).allSatisfy(option ->
                assertThat(option.explanation()).isNotBlank());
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

    private LifecycleRequests.Create request(String condition, String age) {
        return new LifecycleRequests.Create(UUID.randomUUID(), UUID.randomUUID(), null,
                new BigDecimal(condition), new BigDecimal(age));
    }

    private LifecycleResponses.Option option(LifecycleResponses response, OptionType type) {
        return response.options().stream().filter(value -> value.type() == type)
                .findFirst().orElseThrow();
    }
}
