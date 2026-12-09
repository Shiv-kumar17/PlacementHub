package com.placementhub.profile.repository;

import com.placementhub.profile.domain.StudentProfile;
import org.springframework.data.jpa.repository.JpaRepository;

/** Keyed by user id: a student can only ever address their own row. */
public interface StudentProfileRepository extends JpaRepository<StudentProfile, Long> {
}
