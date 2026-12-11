package com.placementhub.opportunity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * A skill named in the email. {@code skillId} points to the skills dictionary, or is
 * {@code null} if the name isn't in it; the raw name is kept either way.
 */
@Embeddable
public class RequiredSkill {

    public enum Requirement { MANDATORY, PREFERRED }

    @Column(name = "skill_id")
    private Long skillId;

    @Column(name = "raw_name", nullable = false, length = 80)
    private String rawName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Requirement requirement;

    protected RequiredSkill() {
    }

    public RequiredSkill(Long skillId, String rawName, Requirement requirement) {
        this.skillId = skillId;
        this.rawName = rawName;
        this.requirement = requirement;
    }

    public Long getSkillId() {
        return skillId;
    }

    public String getRawName() {
        return rawName;
    }

    public Requirement getRequirement() {
        return requirement;
    }
}
