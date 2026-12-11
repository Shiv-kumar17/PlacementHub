package com.placementhub.ai.repository;

import com.placementhub.ai.domain.ExtractionRun;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExtractionRunRepository extends JpaRepository<ExtractionRun, Long> {

    Optional<ExtractionRun> findFirstBySourceEmailIdOrderByIdDesc(Long sourceEmailId);
}
