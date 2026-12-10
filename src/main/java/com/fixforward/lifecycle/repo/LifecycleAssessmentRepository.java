package com.fixforward.lifecycle.repo;

import com.fixforward.lifecycle.domain.LifecycleAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LifecycleAssessmentRepository extends JpaRepository<LifecycleAssessment, UUID> {
    List<LifecycleAssessment> findByCustomerId(UUID customerId);
    Optional<LifecycleAssessment> findByIdAndCustomerId(UUID id, UUID customerId);
}
