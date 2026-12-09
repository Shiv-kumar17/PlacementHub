package com.placementhub.profile.repository;

import com.placementhub.profile.domain.StudentSkill;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentSkillRepository extends JpaRepository<StudentSkill, StudentSkill.Key> {

    List<StudentSkill> findByUserId(Long userId);

    /** One DELETE statement instead of loading and deleting rows one by one. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from StudentSkill s where s.userId = :userId")
    void deleteAllForUser(@Param("userId") Long userId);
}
