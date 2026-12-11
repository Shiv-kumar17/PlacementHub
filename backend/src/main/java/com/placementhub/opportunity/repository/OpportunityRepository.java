package com.placementhub.opportunity.repository;

import com.placementhub.opportunity.domain.Opportunity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Every query is scoped by user id: another student's opportunity is simply not found (404). */
public interface OpportunityRepository extends JpaRepository<Opportunity, Long> {

    List<Opportunity> findByUserId(Long userId);

    Optional<Opportunity> findByUserIdAndPublicId(Long userId, String publicId);

    Optional<Opportunity> findByIdAndUserId(Long id, Long userId);

    Optional<Opportunity> findByUserIdAndCompanyIdAndNormalizedRoleAndDriveWindowKey(Long userId, Long companyId,
            String normalizedRole, String driveWindowKey);

    @Query("select distinct o from Opportunity o join o.sources s where o.userId = :userId and s.sourceEmailId = :emailId")
    List<Opportunity> findByUserIdAndSourceEmail(@Param("userId") Long userId, @Param("emailId") Long emailId);
}
