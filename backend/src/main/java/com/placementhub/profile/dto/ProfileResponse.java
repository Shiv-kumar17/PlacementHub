package com.placementhub.profile.dto;

import com.placementhub.profile.domain.DegreeType;
import com.placementhub.profile.domain.StudentProfile;
import java.math.BigDecimal;
import java.time.Instant;

public record ProfileResponse(
        String collegeName,
        DegreeType degree,
        String branchCode,
        String branchName,
        String specialization,
        int graduationYear,
        int currentSemester,
        BigDecimal cgpa,
        BigDecimal class10Percentage,
        BigDecimal class12Percentage,
        BigDecimal diplomaPercentage,
        int activeBacklogs,
        int historicalBacklogs,
        String timezone,
        int version,
        Instant updatedAt) {

    public static ProfileResponse from(StudentProfile p, String branchName) {
        return new ProfileResponse(p.getCollegeName(), p.getDegree(), p.getBranchCode(), branchName,
                p.getSpecialization(), p.getGraduationYear(), p.getCurrentSemester(), p.getCgpa(),
                p.getClass10Percentage(), p.getClass12Percentage(), p.getDiplomaPercentage(),
                p.getActiveBacklogs(), p.getHistoricalBacklogs(), p.getTimezone(), p.getVersion(), p.getUpdatedAt());
    }
}
