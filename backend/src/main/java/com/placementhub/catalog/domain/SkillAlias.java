package com.placementhub.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Alternative spelling of a skill, e.g. "js" for JavaScript. */
@Entity
@Table(name = "skill_aliases")
public class SkillAlias {

    @Id
    @Column(name = "alias_normalized", length = 80)
    private String aliasNormalized;

    @Column(name = "skill_id", nullable = false)
    private Long skillId;

    protected SkillAlias() {
    }

    public String getAliasNormalized() {
        return aliasNormalized;
    }

    public Long getSkillId() {
        return skillId;
    }
}
