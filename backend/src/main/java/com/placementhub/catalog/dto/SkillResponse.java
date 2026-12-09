package com.placementhub.catalog.dto;

import com.placementhub.catalog.domain.SkillCategory;

/** Skill as returned by the public API (no internal id). */
public record SkillResponse(String name, SkillCategory category) {

    public static SkillResponse from(SkillView view) {
        return new SkillResponse(view.name(), view.category());
    }
}
