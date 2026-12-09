package com.placementhub.catalog.repository;

import com.placementhub.catalog.domain.SkillAlias;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillAliasRepository extends JpaRepository<SkillAlias, String> {

    List<SkillAlias> findByAliasNormalizedIn(Collection<String> aliases);
}
