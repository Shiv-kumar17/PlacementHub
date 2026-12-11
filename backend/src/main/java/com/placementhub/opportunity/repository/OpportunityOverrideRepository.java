package com.placementhub.opportunity.repository;

import com.placementhub.opportunity.domain.OpportunityOverride;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OpportunityOverrideRepository extends JpaRepository<OpportunityOverride, Long> {

    /** Which fields of this opportunity the student has corrected (each listed once). */
    @Query("select distinct o.fieldPath from OpportunityOverride o where o.opportunityId = :id")
    List<String> findFieldPaths(@Param("id") Long opportunityId);

    boolean existsByOpportunityIdAndFieldPath(Long opportunityId, String fieldPath);
}
