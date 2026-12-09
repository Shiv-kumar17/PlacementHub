package com.placementhub.profile.repository;

import com.placementhub.profile.domain.StudentPreferences;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentPreferencesRepository extends JpaRepository<StudentPreferences, Long> {

    /** Loads both collections with the row (avoids two lazy follow-up queries). */
    @EntityGraph(attributePaths = {"preferredRoles", "preferredLocations"})
    Optional<StudentPreferences> findWithListsByUserId(Long userId);
}
