package com.placementhub.catalog.dto;

import com.placementhub.catalog.domain.Skill;
import com.placementhub.catalog.domain.SkillCategory;

/**
 * How other modules see a skill. They get this record, never the JPA entity, so the
 * catalog's persistence model can change without touching profile or opportunity code.
 */
public record SkillView(Long id, String name, SkillCategory category) {

    public static SkillView from(Skill skill) {
        return new SkillView(skill.getId(), skill.getCanonicalName(), skill.getCategory());
    }
}
