package com.placementhub.opportunity.repository;

import com.placementhub.opportunity.domain.OpportunityEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OpportunityEventRepository extends JpaRepository<OpportunityEvent, Long> {

    List<OpportunityEvent> findByOpportunityIdOrderByCreatedAtAscIdAsc(Long opportunityId);
}
