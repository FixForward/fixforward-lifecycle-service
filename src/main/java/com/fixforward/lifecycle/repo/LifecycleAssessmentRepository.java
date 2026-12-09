package com.fixforward.lifecycle.repo;

import com.fixforward.lifecycle.domain.LifecycleAssessment;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LifecycleAssessmentRepository extends JpaRepository<LifecycleAssessment, UUID> {

    @EntityGraph(attributePaths = "options")
    Optional<LifecycleAssessment> findByIdAndCustomerId(UUID id, UUID customerId);

    @EntityGraph(attributePaths = "options")
    List<LifecycleAssessment> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);
}
