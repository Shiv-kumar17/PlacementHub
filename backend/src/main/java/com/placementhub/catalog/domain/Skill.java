package com.placementhub.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A skill in the shared dictionary (reference data). Read-only in code. */
@Entity
@Table(name = "skills")
public class Skill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "canonical_name", nullable = false, length = 80)
    private String canonicalName;

    @Column(name = "normalized_name", nullable = false, length = 80)
    private String normalizedName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SkillCategory category;

    protected Skill() {
    }

    public Long getId() {
        return id;
    }

    public String getCanonicalName() {
        return canonicalName;
    }

    public String getNormalizedName() {
        return normalizedName;
    }

    public SkillCategory getCategory() {
        return category;
    }
}
