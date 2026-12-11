package com.placementhub.ai.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Audit record of one provider run over one email: who extracted (provider, model, rule or
 * prompt version), how long it took, what came back before validation, and what the validator
 * rejected. Refers to the email by id only (it belongs to the email-processing module).
 */
@Entity
@Table(name = "extraction_runs")
public class ExtractionRun {

    public static final String SCHEMA_VERSION = "v1";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "source_email_id", nullable = false)
    private Long sourceEmailId;

    @Column(nullable = false, length = 16)
    private String provider;

    @Column(length = 80)
    private String model;

    @Column(name = "prompt_version", nullable = false, length = 32)
    private String promptVersion;

    @Column(name = "schema_version", nullable = false, length = 16)
    private String schemaVersion;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(length = 32)
    private String classification;

    @Column(name = "latency_ms", nullable = false)
    private int latencyMs;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_output")
    private String rawOutput;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "validation_issues")
    private String validationIssues;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ExtractionRun() {
    }

    public static ExtractionRun success(Long sourceEmailId, String provider, String model, String promptVersion,
            String classification, int latencyMs, String rawOutputJson, String issuesJson) {
        ExtractionRun run = base(sourceEmailId, provider, model, promptVersion, latencyMs);
        run.status = "SUCCESS";
        run.classification = classification;
        run.rawOutput = rawOutputJson;
        run.validationIssues = issuesJson;
        return run;
    }

    public static ExtractionRun failed(Long sourceEmailId, String provider, String model, String promptVersion, int latencyMs) {
        ExtractionRun run = base(sourceEmailId, provider, model, promptVersion, latencyMs);
        run.status = "FAILED";
        return run;
    }

    private static ExtractionRun base(Long sourceEmailId, String provider, String model, String promptVersion, int latencyMs) {
        ExtractionRun run = new ExtractionRun();
        run.sourceEmailId = sourceEmailId;
        run.provider = provider;
        run.model = model;
        run.promptVersion = promptVersion;
        run.schemaVersion = SCHEMA_VERSION;
        run.latencyMs = latencyMs;
        return run;
    }

    public Long getId() {
        return id;
    }

    public Long getSourceEmailId() {
        return sourceEmailId;
    }

    public String getProvider() {
        return provider;
    }

    public String getPromptVersion() {
        return promptVersion;
    }

    public String getStatus() {
        return status;
    }

    public String getClassification() {
        return classification;
    }

    public String getValidationIssues() {
        return validationIssues;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
