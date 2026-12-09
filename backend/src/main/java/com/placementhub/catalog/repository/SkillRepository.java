package com.placementhub.catalog.repository;

import com.placementhub.catalog.domain.Skill;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SkillRepository extends JpaRepository<Skill, Long> {

    List<Skill> findByNormalizedNameIn(Collection<String> normalizedNames);

    /**
     * Case-insensitive "contains" search over canonical names and aliases. The pattern must
     * already have LIKE wildcards escaped with '!' (see CatalogService), so user input such
     * as "%" or "_" is matched literally.
     */
    @Query("""
            select s from Skill s
            where s.normalizedName like :pattern escape '!'
               or s.id in (select a.skillId from SkillAlias a where a.aliasNormalized like :pattern escape '!')
            order by s.canonicalName
            """)
    List<Skill> search(@Param("pattern") String pattern, Pageable pageable);
}
