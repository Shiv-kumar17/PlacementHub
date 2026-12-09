package com.placementhub.profile.repository;

import com.placementhub.profile.domain.CareerWeights;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CareerWeightsRepository extends JpaRepository<CareerWeights, Long> {

    @EntityGraph(attributePaths = "preferredCompanyTypes")
    Optional<CareerWeights> findWithCompanyTypesByUserId(Long userId);
}
