package com.placementhub.opportunity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A student's correction of one field: the value before and after, as JSON. */
@Entity
@Table(name = "opportunity_field_overrides")
public class OpportunityOverride {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "opportunity_id", nullable = false, updatable = false)
    private Long opportunityId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "field_path", nullable = false, length = 40, updatable = false)
    private String fieldPath;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "old_value", updatable = false)
    private String oldValue;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_value", updatable = false)
    private String newValue;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected OpportunityOverride() {
    }

    public OpportunityOverride(Long opportunityId, Long userId, String fieldPath, String oldValueJson,
            String newValueJson, Instant createdAt) {
        this.opportunityId = opportunityId;
        this.userId = userId;
        this.fieldPath = fieldPath;
        this.oldValue = oldValueJson;
        this.newValue = newValueJson;
        this.createdAt = createdAt;
    }

    public String getFieldPath() {
        return fieldPath;
    }
}
