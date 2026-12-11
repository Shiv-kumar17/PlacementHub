package com.placementhub.opportunity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** One entry in an opportunity's history: what changed, from what, to what, and which email said so. */
@Entity
@Table(name = "opportunity_events")
public class OpportunityEvent {

    public enum Type {
        DEADLINE_CHANGED,
        CANCELLED,
        SHORTLIST_NOTICE,
        ASSESSMENT_NOTICE,
        INTERVIEW_NOTICE,
        RESULT_NOTICE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "opportunity_id", nullable = false, updatable = false)
    private Long opportunityId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32, updatable = false)
    private Type type;

    @Column(name = "old_value", length = 300, updatable = false)
    private String oldValue;

    @Column(name = "new_value", length = 300, updatable = false)
    private String newValue;

    @Column(name = "source_email_id")
    private Long sourceEmailId;

    @Column(name = "email_public_id", length = 26, columnDefinition = "char(26)")
    private String emailPublicId;

    @Column(name = "email_subject", length = 500)
    private String emailSubject;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected OpportunityEvent() {
    }

    public OpportunityEvent(Long opportunityId, Type type, String oldValue, String newValue, Long sourceEmailId,
            String emailPublicId, String emailSubject, Instant createdAt) {
        this.opportunityId = opportunityId;
        this.type = type;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.sourceEmailId = sourceEmailId;
        this.emailPublicId = emailPublicId;
        this.emailSubject = emailSubject;
        this.createdAt = createdAt;
    }

    public Type getType() {
        return type;
    }

    public String getOldValue() {
        return oldValue;
    }

    public String getNewValue() {
        return newValue;
    }

    public String getEmailPublicId() {
        return emailPublicId;
    }

    public String getEmailSubject() {
        return emailSubject;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
