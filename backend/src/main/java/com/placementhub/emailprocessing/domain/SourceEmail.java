package com.placementhub.emailprocessing.domain;

import com.placementhub.ai.model.EmailCategory;
import com.placementhub.common.PublicIds;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * One email in a student's private inbox copy (pasted, uploaded, or later synced from Gmail).
 * {@code bodyText} is normalized plain text; raw HTML is never stored.
 */
@Entity
@Table(name = "source_emails")
public class SourceEmail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id", nullable = false, length = 26, updatable = false, columnDefinition = "char(26)")
    private String publicId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16, updatable = false)
    private EmailOrigin origin;

    @Column(length = 320)
    private String sender;

    @Column(length = 500)
    private String subject;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "content_hash", nullable = false, length = 64, columnDefinition = "char(64)")
    private String contentHash;

    @Column(name = "body_text", columnDefinition = "MEDIUMTEXT")
    private String bodyText;

    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private EmailCategory classification;

    @Enumerated(EnumType.STRING)
    @Column(name = "processing_status", nullable = false, length = 24)
    private ProcessingStatus processingStatus;

    @Column(name = "status_detail", length = 300)
    private String statusDetail;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SourceEmail() {
    }

    public static SourceEmail received(Long userId, EmailOrigin origin, String sender, String subject, String bodyText,
            String contentHash, Instant receivedAt) {
        SourceEmail email = new SourceEmail();
        email.publicId = PublicIds.newId();
        email.userId = userId;
        email.origin = origin;
        email.sender = sender;
        email.subject = subject;
        email.bodyText = bodyText;
        email.contentHash = contentHash;
        email.receivedAt = receivedAt;
        email.processingStatus = ProcessingStatus.PENDING_EXTRACTION;
        return email;
    }

    public void classified(EmailCategory category) {
        this.classification = category;
    }

    public void markExtracted() {
        setStatus(ProcessingStatus.EXTRACTED, null);
    }

    public void markSkipped(String detail) {
        setStatus(ProcessingStatus.SKIPPED, detail);
    }

    public void markNeedsReview(String detail) {
        setStatus(ProcessingStatus.NEEDS_REVIEW, detail);
    }

    public void markFailed(String detail) {
        setStatus(ProcessingStatus.FAILED, detail);
    }

    private void setStatus(ProcessingStatus status, String detail) {
        this.processingStatus = status;
        this.statusDetail = detail == null || detail.length() <= 300 ? detail : detail.substring(0, 300);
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

    public EmailOrigin getOrigin() {
        return origin;
    }

    public String getSender() {
        return sender;
    }

    public String getSubject() {
        return subject;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public String getBodyText() {
        return bodyText;
    }

    public EmailCategory getClassification() {
        return classification;
    }

    public ProcessingStatus getProcessingStatus() {
        return processingStatus;
    }

    public String getStatusDetail() {
        return statusDetail;
    }
}
