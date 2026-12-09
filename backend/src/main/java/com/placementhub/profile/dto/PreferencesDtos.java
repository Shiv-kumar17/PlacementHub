package com.placementhub.profile.dto;

import com.placementhub.catalog.domain.CompanyCategory;
import com.placementhub.common.money.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;

public final class PreferencesDtos {

    private PreferencesDtos() {
    }

    public record PreferencesRequest(
            @Size(max = 10) List<@NotBlank @Size(max = 80) String> preferredRoles,
            @Size(max = 10) List<@NotBlank @Size(max = 80) String> preferredLocations,
            @Valid Money expectedCtc,
            @Size(max = 2000) String careerGoals,
            Integer version) {
    }

    /** {@code version} is null until the student has saved preferences once. */
    public record PreferencesResponse(List<String> preferredRoles, List<String> preferredLocations,
            Money expectedCtc, String careerGoals, Integer version) {
    }

    /** Each weight: 0 = ignore this factor, 10 = most important. At least one must be above 0. */
    public record CareerWeightsRequest(
            @NotNull @Min(0) @Max(10) Integer salary,
            @NotNull @Min(0) @Max(10) Integer careerGrowth,
            @NotNull @Min(0) @Max(10) Integer learning,
            @NotNull @Min(0) @Max(10) Integer workLifeBalance,
            @NotNull @Min(0) @Max(10) Integer jobSecurity,
            @NotNull @Min(0) @Max(10) Integer companyType,
            @NotNull @Min(0) @Max(10) Integer jobRole,
            @NotNull @Min(0) @Max(10) Integer location,
            @NotNull @Min(0) @Max(10) Integer techStack,
            @NotNull @Min(0) @Max(10) Integer employmentConditions,
            Set<CompanyCategory> preferredCompanyTypes,
            Integer version) {
    }

    /** {@code customized} is false while the defaults (all 5) are in effect. */
    public record CareerWeightsResponse(int salary, int careerGrowth, int learning, int workLifeBalance,
            int jobSecurity, int companyType, int jobRole, int location, int techStack, int employmentConditions,
            Set<CompanyCategory> preferredCompanyTypes, boolean customized, Integer version) {
    }
}
