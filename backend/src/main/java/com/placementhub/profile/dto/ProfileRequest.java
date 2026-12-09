package com.placementhub.profile.dto;

import com.placementhub.profile.domain.DegreeType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Full replacement of the academic profile (PUT). Field-level limits are here; rules that
 * involve several fields or the current date are in {@code ProfileRules}.
 *
 * @param version the version the client last read; if it is stale the request is rejected
 *                with 409 so one tab cannot silently overwrite another tab's changes
 */
public record ProfileRequest(
        @NotBlank @Size(max = 150) String collegeName,
        @NotNull DegreeType degree,
        @NotBlank @Size(max = 16) String branchCode,
        @Size(max = 120) String specialization,
        @NotNull Integer graduationYear,
        @NotNull @Min(1) @Max(12) Integer currentSemester,
        @NotNull @DecimalMin("0.00") @DecimalMax("10.00") @Digits(integer = 2, fraction = 2) BigDecimal cgpa,
        @NotNull @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal class10Percentage,
        @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal class12Percentage,
        @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal diplomaPercentage,
        @NotNull @Min(0) @Max(99) Integer activeBacklogs,
        @NotNull @Min(0) @Max(99) Integer historicalBacklogs,
        @Size(max = 40) String timezone,
        Integer version) {
}
