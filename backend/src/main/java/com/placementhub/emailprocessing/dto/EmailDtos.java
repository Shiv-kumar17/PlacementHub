package com.placementhub.emailprocessing.dto;

import com.placementhub.ai.model.EmailCategory;
import com.placementhub.ai.model.ValidationIssue;
import com.placementhub.emailprocessing.domain.EmailOrigin;
import com.placementhub.emailprocessing.domain.ProcessingStatus;
import com.placementhub.emailprocessing.domain.SourceEmail;
import com.placementhub.opportunity.dto.OpportunityDtos.OpportunityRef;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class EmailDtos {

    private EmailDtos() {
    }

    /**
     * POST /emails/paste. {@code sample=true} marks the built-in fictional sample: everything
     * created from it is flagged as demo data and badged in the UI.
     */
    public record PasteRequest(
            @Size(max = 500) String subject,
            @Size(max = 320) String sender,
            @NotBlank @Size(max = 100_000) String body,
            Boolean sample) {
    }

    /** A validator finding, shown so the student knows what was dropped and why. */
    public record Issue(int opportunityIndex, String field, String code, String message) {
        public static Issue from(ValidationIssue issue) {
            return new Issue(issue.opportunityIndex(), issue.field(), issue.code(), issue.message());
        }
    }

    public record IngestionResult(
            String emailId,
            ProcessingStatus status,
            EmailCategory category,
            boolean duplicate,
            String message,
            List<OpportunityRef> opportunities,
            List<Issue> issues) {
    }

    public record EmailSummary(String id, String subject, String sender, EmailOrigin origin, Instant receivedAt,
            EmailCategory category, ProcessingStatus status, String statusDetail) {

        public static EmailSummary from(SourceEmail e) {
            return new EmailSummary(e.getPublicId(), e.getSubject(), e.getSender(), e.getOrigin(), e.getReceivedAt(),
                    e.getClassification(), e.getProcessingStatus(), e.getStatusDetail());
        }
    }

    /** The stored plain text (never HTML), how it was read, and what it produced. */
    public record EmailDetail(EmailSummary email, String body, String readBy, List<Issue> issues,
            List<OpportunityRef> opportunities) {
    }
}
