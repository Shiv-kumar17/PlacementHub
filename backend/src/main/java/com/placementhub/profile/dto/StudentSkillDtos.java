package com.placementhub.profile.dto;

import com.placementhub.catalog.domain.SkillCategory;
import com.placementhub.profile.domain.SkillSource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class StudentSkillDtos {

    private StudentSkillDtos() {
    }

    /** PUT /me/skills body: the complete list (replace-all). Names may be aliases ("js"). */
    public record UpdateRequest(@NotNull @Size(max = 100) List<@Valid @NotNull Entry> skills) {
    }

    public record Entry(@NotBlank @Size(max = 80) String name, @NotNull @Min(1) @Max(5) Integer proficiency) {
    }

    public record Response(String name, SkillCategory category, int proficiency, SkillSource source) {
    }
}
