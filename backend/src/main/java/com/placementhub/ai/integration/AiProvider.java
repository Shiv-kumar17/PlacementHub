package com.placementhub.ai.integration;

import com.placementhub.ai.model.EmailCategory;
import com.placementhub.ai.model.EmailContent;
import com.placementhub.ai.model.RawFollowUp;
import com.placementhub.ai.model.RawOpportunity;
import java.util.List;

/**
 * Port for whatever reads placement emails: the deterministic {@link MockAiProvider} today,
 * a Gemini client later (docs/INTEGRATIONS.md §3.1). Implementations only ever return data;
 * they cannot change anything in the system. Their output is untrusted and is validated by
 * {@code ExtractionValidator} before use.
 */
public interface AiProvider {

    /** Stored on every extraction run, e.g. {@code MOCK} or {@code GEMINI}. */
    String name();

    /** Model identifier, or {@code null} for rule-based providers. */
    String model();

    /** Version of the prompt or rule set, so results can be traced and re-run. */
    String promptVersion();

    EmailCategory classify(EmailContent email);

    /** Zero or more opportunities announced in the email (one email may list several companies). */
    List<RawOpportunity> extract(EmailContent email);

    /** For a {@link EmailCategory#DEADLINE_CHANGE} email: the new deadline it announces, if readable. */
    RawFollowUp extractFollowUp(EmailContent email);
}
