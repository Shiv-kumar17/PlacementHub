package com.placementhub.emailprocessing.repository;

import com.placementhub.emailprocessing.domain.SourceEmail;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SourceEmailRepository extends JpaRepository<SourceEmail, Long> {

    Optional<SourceEmail> findFirstByUserIdAndContentHashOrderByIdAsc(Long userId, String contentHash);

    /** Always scoped by user: another student's email id simply isn't found (404). */
    Optional<SourceEmail> findByUserIdAndPublicId(Long userId, String publicId);

    List<SourceEmail> findByUserIdOrderByReceivedAtDescIdDesc(Long userId, Pageable page);
}
