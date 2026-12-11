package com.placementhub.opportunity.domain;

import com.placementhub.common.PublicIds;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.SecondaryTable;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * One placement opportunity in one student's list (opportunities are per user: they come
 * from a private inbox, docs/DATABASE.md §1.1). The company is global and referenced by id.
 *
 * <p>Requirements live in {@code opportunity_requirements} (mapped here as a secondary table)
 * and the list-valued rules in their own collection tables (ADR-019). A {@code null}
 * requirement means "the email does not say". Collections load lazily and in batches.
 */
@Entity
@Table(name = "opportunities")
@SecondaryTable(name = Opportunity.REQUIREMENTS, pkJoinColumns = @PrimaryKeyJoinColumn(name = "opportunity_id"))
public class Opportunity {

    static final String REQUIREMENTS = "opportunity_requirements";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, length = 26, updatable = false, columnDefinition = "char(26)")
    private String publicId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(length = 200)
    private String title;

    @Column(name = "normalized_role", nullable = false, length = 200)
    private String normalizedRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", length = 16)
    private EmploymentType employmentType;

    @Column(name = "ctc_paise")
    private Long ctcPaise;

    @Column(name = "stipend_monthly_paise")
    private Long stipendMonthlyPaise;

    @Column(nullable = false, length = 3, columnDefinition = "char(3)")
    private String currency = "INR";

    @Column(name = "compensation_raw", length = 300)
    private String compensationRaw;

    @Column(name = "registration_deadline")
    private Instant registrationDeadline;

    @Column(name = "deadline_time_stated", nullable = false)
    private boolean deadlineTimeStated;

    @Column(name = "deadline_timezone_stated", nullable = false)
    private boolean deadlineTimezoneStated;

    @Column(name = "registration_url", length = 2000)
    private String registrationUrl;

    @Column(name = "bond_details", length = 500)
    private String bondDetails;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private OpportunityStatus status = OpportunityStatus.OPEN;

    @Column(name = "drive_window_key", nullable = false, length = 7, columnDefinition = "char(7)")
    private String driveWindowKey;

    @Column(name = "is_demo", nullable = false)
    private boolean demo;

    // ---------------------------------------------------------- requirements (secondary table)
    @Column(name = "min_cgpa", table = REQUIREMENTS, precision = 4, scale = 2)
    private BigDecimal minCgpa;

    @Column(name = "min_class10_pct", table = REQUIREMENTS, precision = 5, scale = 2)
    private BigDecimal minClass10Pct;

    @Column(name = "min_class12_pct", table = REQUIREMENTS, precision = 5, scale = 2)
    private BigDecimal minClass12Pct;

    @Column(name = "max_active_backlogs", table = REQUIREMENTS)
    private Short maxActiveBacklogs;

    @Column(name = "max_historical_backlogs", table = REQUIREMENTS)
    private Short maxHistoricalBacklogs;

    @Column(name = "all_branches", table = REQUIREMENTS, nullable = false)
    private boolean allBranches;

    @Column(name = "extra_conditions", table = REQUIREMENTS, columnDefinition = "TEXT")
    private String extraConditions;

    @ElementCollection
    @BatchSize(size = 50)
    @CollectionTable(name = "opportunity_eligible_branches", joinColumns = @JoinColumn(name = "opportunity_id"))
    @Column(name = "branch_code", length = 16)
    private Set<String> eligibleBranches = new LinkedHashSet<>();

    @ElementCollection
    @BatchSize(size = 50)
    @CollectionTable(name = "opportunity_unmatched_branches", joinColumns = @JoinColumn(name = "opportunity_id"))
    @Column(name = "raw_name", length = 120)
    private Set<String> unmatchedBranches = new LinkedHashSet<>();

    @ElementCollection
    @BatchSize(size = 50)
    @CollectionTable(name = "opportunity_grad_years", joinColumns = @JoinColumn(name = "opportunity_id"))
    @Column(name = "grad_year")
    private Set<Short> gradYears = new LinkedHashSet<>();

    @ElementCollection
    @BatchSize(size = 50)
    @CollectionTable(name = "opportunity_skills", joinColumns = @JoinColumn(name = "opportunity_id"))
    private List<RequiredSkill> skills = new ArrayList<>();

    @ElementCollection
    @BatchSize(size = 50)
    @CollectionTable(name = "opportunity_field_evidence", joinColumns = @JoinColumn(name = "opportunity_id"))
    @MapKeyColumn(name = "field_name", length = 40)
    @Column(name = "quote", length = 500)
    private Map<String, String> evidence = new LinkedHashMap<>();

    @ElementCollection
    @BatchSize(size = 50)
    @CollectionTable(name = "opportunity_source_emails", joinColumns = @JoinColumn(name = "opportunity_id"))
    private List<SourceLink> sources = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private Integer version;

    protected Opportunity() {
    }

    public static Opportunity create(Long userId, Long companyId, String title, String normalizedRole, String driveWindowKey,
            boolean demo) {
        Opportunity o = new Opportunity();
        o.publicId = PublicIds.newId();
        o.userId = userId;
        o.companyId = companyId;
        o.title = title;
        o.normalizedRole = normalizedRole;
        o.driveWindowKey = driveWindowKey;
        o.demo = demo;
        return o;
    }

    public void setOffer(EmploymentType employmentType, Long ctcPaise, Long stipendMonthlyPaise, String compensationRaw,
            String bondDetails) {
        this.employmentType = employmentType;
        this.ctcPaise = ctcPaise;
        this.stipendMonthlyPaise = stipendMonthlyPaise;
        this.compensationRaw = compensationRaw;
        this.bondDetails = bondDetails;
    }

    public void setRegistration(Instant deadline, boolean timeStated, boolean timezoneStated, String url) {
        this.registrationDeadline = deadline;
        this.deadlineTimeStated = deadline != null && timeStated;
        this.deadlineTimezoneStated = deadline != null && timezoneStated;
        this.registrationUrl = url;
    }

    /** A follow-up moved the deadline. The caller records the change as an {@link OpportunityEvent}. */
    public void changeDeadline(Instant deadline, boolean timeStated, boolean timezoneStated) {
        this.registrationDeadline = deadline;
        this.deadlineTimeStated = timeStated;
        this.deadlineTimezoneStated = timezoneStated;
    }

    /** The placement cell called the drive off. */
    public void cancel() {
        this.status = OpportunityStatus.CANCELLED;
    }

    public String getNormalizedRole() {
        return normalizedRole;
    }

    // ---------------------------------------------------------- student corrections (FR-3.5)
    // Values arrive validated by OpportunityCorrectionService, which also records each change.

    public void correctTitle(String title, String normalizedRole) {
        this.title = title;
        this.normalizedRole = normalizedRole;
    }

    public void correctEmploymentType(EmploymentType employmentType) {
        this.employmentType = employmentType;
    }

    public void correctCtc(Long paise) {
        this.ctcPaise = paise;
    }

    public void correctStipend(Long paise) {
        this.stipendMonthlyPaise = paise;
    }

    /** A date and time the student chose is exact, so both "stated" flags become true. */
    public void correctDeadline(Instant deadline) {
        this.registrationDeadline = deadline;
        this.deadlineTimeStated = deadline != null;
        this.deadlineTimezoneStated = deadline != null;
    }

    public void correctRegistrationUrl(String url) {
        this.registrationUrl = url;
    }

    public void correctBondDetails(String bondDetails) {
        this.bondDetails = bondDetails;
    }

    public void correctStatus(OpportunityStatus status) {
        this.status = status;
    }

    public void correctMinCgpa(BigDecimal value) {
        this.minCgpa = value;
    }

    public void correctMinClass10Pct(BigDecimal value) {
        this.minClass10Pct = value;
    }

    public void correctMinClass12Pct(BigDecimal value) {
        this.minClass12Pct = value;
    }

    public void correctMaxActiveBacklogs(Integer value) {
        this.maxActiveBacklogs = value == null ? null : value.shortValue();
    }

    public void correctMaxHistoricalBacklogs(Integer value) {
        this.maxHistoricalBacklogs = value == null ? null : value.shortValue();
    }

    public void correctAllBranches(boolean allBranches) {
        this.allBranches = allBranches;
    }

    /** The student's list replaces the recognised codes and settles any names we couldn't map. */
    public void correctBranches(Set<String> codes) {
        this.eligibleBranches.clear();
        this.eligibleBranches.addAll(codes);
        this.unmatchedBranches.clear();
    }

    public void correctGradYears(List<Integer> years) {
        this.gradYears.clear();
        years.forEach(y -> this.gradYears.add(y.shortValue()));
    }

    public void correctExtraConditions(String text) {
        this.extraConditions = text;
    }

    public String getDriveWindowKey() {
        return driveWindowKey;
    }

    public void setRequirements(BigDecimal minCgpa, BigDecimal minClass10Pct, BigDecimal minClass12Pct,
            Integer maxActiveBacklogs, Integer maxHistoricalBacklogs, boolean allBranches, Set<String> branchCodes,
            List<String> unmatchedBranches, List<Integer> gradYears, String extraConditions) {
        this.minCgpa = minCgpa;
        this.minClass10Pct = minClass10Pct;
        this.minClass12Pct = minClass12Pct;
        this.maxActiveBacklogs = maxActiveBacklogs == null ? null : maxActiveBacklogs.shortValue();
        this.maxHistoricalBacklogs = maxHistoricalBacklogs == null ? null : maxHistoricalBacklogs.shortValue();
        this.allBranches = allBranches;
        this.extraConditions = extraConditions;
        this.eligibleBranches.clear();
        this.eligibleBranches.addAll(branchCodes);
        this.unmatchedBranches.clear();
        this.unmatchedBranches.addAll(unmatchedBranches);
        this.gradYears.clear();
        gradYears.forEach(y -> this.gradYears.add(y.shortValue()));
    }

    public void setSkills(List<RequiredSkill> skills) {
        this.skills.clear();
        this.skills.addAll(skills);
    }

    public void setEvidence(Map<String, String> evidence) {
        this.evidence.clear();
        this.evidence.putAll(evidence);
    }

    /** @return false if this email was already linked (re-pasting the same email changes nothing). */
    public boolean linkSource(SourceLink link) {
        if (sources.stream().anyMatch(s -> s.getSourceEmailId().equals(link.getSourceEmailId()))) {
            return false;
        }
        sources.add(link);
        return true;
    }

    public Long getId() {
        return id;
    }

    public String getPublicId() {
        return publicId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public String getTitle() {
        return title;
    }

    public EmploymentType getEmploymentType() {
        return employmentType;
    }

    public Long getCtcPaise() {
        return ctcPaise;
    }

    public Long getStipendMonthlyPaise() {
        return stipendMonthlyPaise;
    }

    public String getCompensationRaw() {
        return compensationRaw;
    }

    public Instant getRegistrationDeadline() {
        return registrationDeadline;
    }

    public boolean isDeadlineTimeStated() {
        return deadlineTimeStated;
    }

    public boolean isDeadlineTimezoneStated() {
        return deadlineTimezoneStated;
    }

    public String getRegistrationUrl() {
        return registrationUrl;
    }

    public String getBondDetails() {
        return bondDetails;
    }

    public OpportunityStatus getStatus() {
        return status;
    }

    public boolean isDemo() {
        return demo;
    }

    public BigDecimal getMinCgpa() {
        return minCgpa;
    }

    public BigDecimal getMinClass10Pct() {
        return minClass10Pct;
    }

    public BigDecimal getMinClass12Pct() {
        return minClass12Pct;
    }

    public Integer getMaxActiveBacklogs() {
        return maxActiveBacklogs == null ? null : maxActiveBacklogs.intValue();
    }

    public Integer getMaxHistoricalBacklogs() {
        return maxHistoricalBacklogs == null ? null : maxHistoricalBacklogs.intValue();
    }

    public boolean isAllBranches() {
        return allBranches;
    }

    public String getExtraConditions() {
        return extraConditions;
    }

    public Set<String> getEligibleBranches() {
        return eligibleBranches;
    }

    public Set<String> getUnmatchedBranches() {
        return unmatchedBranches;
    }

    public Set<Short> getGradYears() {
        return gradYears;
    }

    public List<RequiredSkill> getSkills() {
        return skills;
    }

    public Map<String, String> getEvidence() {
        return evidence;
    }

    public List<SourceLink> getSources() {
        return sources;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Integer getVersion() {
        return version;
    }
}
