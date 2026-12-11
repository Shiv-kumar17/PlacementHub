package com.placementhub.eligibility.domain;

import com.placementhub.eligibility.engine.EligibilityEngine.Verdict;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * The latest verdict for one opportunity: a computed snapshot, rewritten whole on every
 * recalculation (so the rule list is stored as JSON). {@code profileVersion} records which
 * version of the student's profile it was computed against.
 */
@Entity
@Table(name = "eligibility_results")
public class EligibilityResult {

    @Id
    @Column(name = "opportunity_id")
    private Long opportunityId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Verdict verdict;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "rule_results", nullable = false)
    private String ruleResults;

    @Column(name = "profile_version")
    private Integer profileVersion;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;

    protected EligibilityResult() {
    }

    public static EligibilityResult newFor(Long opportunityId, Long userId) {
        EligibilityResult result = new EligibilityResult();
        result.opportunityId = opportunityId;
        result.userId = userId;
        return result;
    }

    public void update(Verdict verdict, String ruleResultsJson, int profileVersion, Instant computedAt) {
        this.verdict = verdict;
        this.ruleResults = ruleResultsJson;
        this.profileVersion = profileVersion;
        this.computedAt = computedAt;
    }

    public Long getOpportunityId() {
        return opportunityId;
    }

    public Verdict getVerdict() {
        return verdict;
    }

    public String getRuleResults() {
        return ruleResults;
    }

    public Integer getProfileVersion() {
        return profileVersion;
    }

    public Instant getComputedAt() {
        return computedAt;
    }
}
