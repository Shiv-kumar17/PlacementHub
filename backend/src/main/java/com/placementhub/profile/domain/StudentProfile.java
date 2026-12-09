package com.placementhub.profile.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * A student's academic profile: the facts the eligibility engine compares against company
 * requirements. Shares its primary key with {@code users} (one profile per user).
 *
 * <p>Refers to the user and branch by id only, with no JPA association to the auth or
 * catalog modules, so modules stay decoupled; the database foreign keys keep integrity.
 */
@Entity
@Table(name = "student_profiles")
public class StudentProfile {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "college_name", nullable = false, length = 150)
    private String collegeName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DegreeType degree;

    @Column(name = "branch_code", nullable = false, length = 16)
    private String branchCode;

    @Column(length = 120)
    private String specialization;

    @Column(name = "graduation_year", nullable = false)
    private short graduationYear;

    @Column(name = "current_semester", nullable = false)
    private byte currentSemester;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal cgpa;

    @Column(name = "class10_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal class10Percentage;

    @Column(name = "class12_percentage", precision = 5, scale = 2)
    private BigDecimal class12Percentage;

    @Column(name = "diploma_percentage", precision = 5, scale = 2)
    private BigDecimal diplomaPercentage;

    @Column(name = "active_backlogs", nullable = false)
    private short activeBacklogs;

    @Column(name = "historical_backlogs", nullable = false)
    private short historicalBacklogs;

    @Column(nullable = false, length = 40)
    private String timezone;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * Optimistic-lock version. A wrapper type, so Spring Data treats {@code null} as "new"
     * and calls persist (the id is assigned by us, so it cannot use a null id for that).
     * Also serves as the profile version that eligibility results are computed against.
     */
    @Version
    private Integer version;

    protected StudentProfile() {
    }

    public static StudentProfile newFor(Long userId) {
        StudentProfile profile = new StudentProfile();
        profile.userId = userId;
        return profile;
    }

    public boolean isNew() {
        return version == null;
    }

    /** Replaces every field. Input has already been validated by {@code ProfileRules}. */
    public void update(AcademicDetails details) {
        this.collegeName = details.collegeName();
        this.degree = details.degree();
        this.branchCode = details.branchCode();
        this.specialization = details.specialization();
        this.graduationYear = (short) details.graduationYear();
        this.currentSemester = (byte) details.currentSemester();
        this.cgpa = details.cgpa();
        this.class10Percentage = details.class10Percentage();
        this.class12Percentage = details.class12Percentage();
        this.diplomaPercentage = details.diplomaPercentage();
        this.activeBacklogs = (short) details.activeBacklogs();
        this.historicalBacklogs = (short) details.historicalBacklogs();
        this.timezone = details.timezone();
    }

    /** Validated values for {@link #update}. */
    public record AcademicDetails(String collegeName, DegreeType degree, String branchCode, String specialization,
            int graduationYear, int currentSemester, BigDecimal cgpa, BigDecimal class10Percentage,
            BigDecimal class12Percentage, BigDecimal diplomaPercentage, int activeBacklogs,
            int historicalBacklogs, String timezone) {
    }

    public Long getUserId() {
        return userId;
    }

    public String getCollegeName() {
        return collegeName;
    }

    public DegreeType getDegree() {
        return degree;
    }

    public String getBranchCode() {
        return branchCode;
    }

    public String getSpecialization() {
        return specialization;
    }

    public int getGraduationYear() {
        return graduationYear;
    }

    public int getCurrentSemester() {
        return currentSemester;
    }

    public BigDecimal getCgpa() {
        return cgpa;
    }

    public BigDecimal getClass10Percentage() {
        return class10Percentage;
    }

    public BigDecimal getClass12Percentage() {
        return class12Percentage;
    }

    public BigDecimal getDiplomaPercentage() {
        return diplomaPercentage;
    }

    public int getActiveBacklogs() {
        return activeBacklogs;
    }

    public int getHistoricalBacklogs() {
        return historicalBacklogs;
    }

    public String getTimezone() {
        return timezone;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Integer getVersion() {
        return version;
    }
}
