package com.placementhub.eligibility.repository;

import com.placementhub.eligibility.domain.EligibilityResult;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EligibilityResultRepository extends JpaRepository<EligibilityResult, Long> {

    List<EligibilityResult> findByUserId(Long userId);

    Optional<EligibilityResult> findByOpportunityIdAndUserId(Long opportunityId, Long userId);
}
