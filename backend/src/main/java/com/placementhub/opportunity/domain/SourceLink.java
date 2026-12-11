package com.placementhub.opportunity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;

/**
 * An email that mentions the opportunity. The email's public id, subject and date are copied
 * in, so listing sources does not need the email module (no circular module dependency).
 */
@Embeddable
public class SourceLink {

    public enum Relation { CREATED, DUPLICATE, UPDATED_DEADLINE, CANCELLED, OTHER }

    @Column(name = "source_email_id", nullable = false)
    private Long sourceEmailId;

    @Column(name = "email_public_id", nullable = false, length = 26, columnDefinition = "char(26)")
    private String emailPublicId;

    @Column(name = "email_subject", length = 500)
    private String emailSubject;

    @Column(name = "email_received_at", nullable = false)
    private Instant emailReceivedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Relation relation;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected SourceLink() {
    }

    public SourceLink(Long sourceEmailId, String emailPublicId, String emailSubject, Instant emailReceivedAt,
            Relation relation, Instant createdAt) {
        this.sourceEmailId = sourceEmailId;
        this.emailPublicId = emailPublicId;
        this.emailSubject = emailSubject;
        this.emailReceivedAt = emailReceivedAt;
        this.relation = relation;
        this.createdAt = createdAt;
    }

    public Long getSourceEmailId() {
        return sourceEmailId;
    }

    public String getEmailPublicId() {
        return emailPublicId;
    }

    public String getEmailSubject() {
        return emailSubject;
    }

    public Instant getEmailReceivedAt() {
        return emailReceivedAt;
    }

    public Relation getRelation() {
        return relation;
    }
}
