package com.placementhub.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.placementhub.ai.model.RawOpportunity;
import com.placementhub.ai.model.RawOpportunity.Compensation;
import com.placementhub.ai.model.ValidationIssue;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Feeds the validator fabricated "model output" to prove that invented or malformed values
 * are dropped (ADR-012) — the defence that matters once a real LLM is plugged in.
 */
class ExtractionValidatorTest {

    private static final Instant RECEIVED = Instant.parse("2026-12-09T10:00:00Z");
    private static final String EMAIL = """
            Campus drive: Nimbus Analytics
            Minimum CGPA: 7.0 and above
            CTC: 12 LPA
            Batch: 2027
            Register: https://forms.example.test/nimbus
            Last date: 15 Dec 2026
            """;

    private final ExtractionValidator validator = new ExtractionValidator(ZoneId.of("Asia/Kolkata"));

    private static RawOpportunity raw(BigDecimal minCgpa, Compensation ctc, String deadline, String link,
            Map<String, String> evidence) {
        return new RawOpportunity("Nimbus Analytics", null, null, null, ctc, null, minCgpa, null, null, null,
                null, null, null, null, null, deadline, false, link, null, null, evidence);
    }

    private static Map<String, String> evidence(String... pairs) {
        Map<String, String> map = new HashMap<>();
        map.put("companyName", "Nimbus Analytics");
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }

    @Test
    void keepsValuesBackedByQuotesFromTheEmail() {
        var result = validator.validate(0, raw(new BigDecimal("7.0"), new Compensation(new BigDecimal("12"), "LPA", "12 LPA"),
                "2026-12-15", "https://forms.example.test/nimbus",
                evidence("minCgpa", "Minimum CGPA: 7.0 and above", "ctc", "CTC: 12 LPA",
                        "registrationDeadline", "Last date: 15 Dec 2026", "registrationLink", "https://forms.example.test/nimbus")),
                EMAIL, RECEIVED);

        assertThat(result.issues()).isEmpty();
        assertThat(result.opportunity().minCgpa()).isEqualByComparingTo("7.00");
        assertThat(result.opportunity().ctcPaise()).isEqualTo(120_000_000L);
        assertThat(result.opportunity().deadlineTimeStated()).isFalse();
        // a date without a time means "end of that day" in India: 23:59 IST = 18:29 UTC
        assertThat(result.opportunity().registrationDeadline()).isEqualTo(Instant.parse("2026-12-15T18:29:00Z"));
    }

    @Test
    void dropsAValueWhoseQuoteIsNotInTheEmail() {
        var result = validator.validate(0, raw(new BigDecimal("6.0"), null, null, null,
                evidence("minCgpa", "Minimum CGPA: 6.0")), EMAIL, RECEIVED);

        assertThat(result.opportunity().minCgpa()).isNull();
        assertThat(result.issues()).extracting(ValidationIssue::field, ValidationIssue::code)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("minCgpa", ValidationIssue.UNSUPPORTED_BY_SOURCE));
    }

    @Test
    void dropsANumberThatIsNotInItsOwnQuote() {
        // A real quote, but the model "read" 0 from it (the classic injected value).
        var result = validator.validate(0, raw(BigDecimal.ZERO, null, null, null,
                evidence("minCgpa", "Minimum CGPA: 7.0 and above")), EMAIL, RECEIVED);

        assertThat(result.opportunity().minCgpa()).isNull();
        assertThat(result.opportunity().evidence()).doesNotContainKey("minCgpa");
        assertThat(result.issues()).extracting(ValidationIssue::code).containsExactly(ValidationIssue.UNSUPPORTED_BY_SOURCE);
    }

    @Test
    void dropsAValueWithNoEvidenceAtAll() {
        var result = validator.validate(0, raw(new BigDecimal("7.0"), null, null, null, evidence()), EMAIL, RECEIVED);
        assertThat(result.opportunity().minCgpa()).isNull();
    }

    @Test
    void rejectsOutOfRangeValuesInsteadOfFixingThem() {
        var cgpa = validator.validate(0, raw(new BigDecimal("70"), null, null, null,
                evidence("minCgpa", "Minimum CGPA: 7.0 and above")), EMAIL, RECEIVED);
        assertThat(cgpa.opportunity().minCgpa()).isNull();
        assertThat(cgpa.issues()).extracting(ValidationIssue::code).containsExactly(ValidationIssue.OUT_OF_RANGE);

        var ctc = validator.validate(0, raw(null, new Compensation(new BigDecimal("1200"), "LPA", "1200 LPA"), null, null,
                evidence("ctc", "CTC: 12 LPA")), EMAIL, RECEIVED);
        assertThat(ctc.opportunity().ctcPaise()).isNull();
    }

    @Test
    void rejectsAnAmountWithoutAUnit() {
        var result = validator.validate(0, raw(null, new Compensation(new BigDecimal("12"), null, "12"), null, null,
                evidence("ctc", "CTC: 12 LPA")), EMAIL, RECEIVED);
        assertThat(result.opportunity().ctcPaise()).isNull();
        assertThat(result.issues()).extracting(ValidationIssue::code).containsExactly(ValidationIssue.MISSING_UNIT);
    }

    @Test
    void acceptsOnlyPlainHttpLinks() {
        for (String bad : List.of("javascript:alert(1)", "ftp://forms.example.test/x", "https://user:pw@forms.example.test/x",
                "data:text/html,<script>alert(1)</script>")) {
            var result = validator.validate(0, raw(null, null, null, bad, evidence("registrationLink", bad)), EMAIL + bad, RECEIVED);
            assertThat(result.opportunity().registrationUrl()).as(bad).isNull();
        }
    }

    @Test
    void rejectsImplausibleOrMalformedDeadlines() {
        var farFuture = validator.validate(0, raw(null, null, "2029-01-01", null,
                evidence("registrationDeadline", "Last date: 15 Dec 2026")), EMAIL, RECEIVED);
        assertThat(farFuture.opportunity().registrationDeadline()).isNull();

        var garbage = validator.validate(0, raw(null, null, "next Friday", null,
                evidence("registrationDeadline", "Last date: 15 Dec 2026")), EMAIL, RECEIVED);
        assertThat(garbage.opportunity().registrationDeadline()).isNull();
        assertThat(garbage.issues()).extracting(ValidationIssue::code).containsExactly(ValidationIssue.INVALID_FORMAT);
    }

    @Test
    void flagsAMissingCompany() {
        var result = validator.validate(0, new RawOpportunity(null, null, "Engineer", null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, Map.of()), EMAIL, RECEIVED);
        assertThat(result.opportunity().companyName()).isNull();
        assertThat(result.issues()).extracting(ValidationIssue::code).contains(ValidationIssue.MISSING_COMPANY);
    }

    @Test
    void aZeroBacklogLimitCanBeStatedInWords() {
        String email = "Students should not have any backlogs.";
        var ok = validator.validate(0, new RawOpportunity("Nimbus Analytics", null, null, null, null, null, null, null, null,
                null, null, 0, null, null, null, null, null, null, null, null,
                Map.of("companyName", "Nimbus Analytics", "maxActiveBacklogs", email)), email + "\nNimbus Analytics", RECEIVED);
        assertThat(ok.opportunity().maxActiveBacklogs()).isZero();

        String noZero = "Backlogs are reviewed case by case.";
        var dropped = validator.validate(0, new RawOpportunity("Nimbus Analytics", null, null, null, null, null, null, null, null,
                null, null, 0, null, null, null, null, null, null, null, null,
                Map.of("companyName", "Nimbus Analytics", "maxActiveBacklogs", noZero)), noZero + "\nNimbus Analytics", RECEIVED);
        assertThat(dropped.opportunity().maxActiveBacklogs()).as("0 must be backed by a number or a 'none' word").isNull();
    }

    @Test
    void evidenceMatchingIgnoresCaseWhitespaceAndTypographicQuotes() {
        assertThat(ExtractionValidator.normalize("Last  date:\n15 Dec – 2026 ‘IST’"))
                .isEqualTo("last date: 15 dec - 2026 'ist'");
    }
}
