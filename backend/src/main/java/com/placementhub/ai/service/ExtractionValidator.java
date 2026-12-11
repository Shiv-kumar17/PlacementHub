package com.placementhub.ai.service;

import com.placementhub.ai.model.EmploymentType;
import com.placementhub.ai.model.RawOpportunity;
import com.placementhub.ai.model.RawFollowUp;
import com.placementhub.ai.model.RawOpportunity.Compensation;
import com.placementhub.ai.model.ValidatedFollowUp;
import com.placementhub.ai.model.ValidatedOpportunity;
import com.placementhub.ai.model.ValidationIssue;
import java.math.BigDecimal;
import com.placementhub.common.web.SafeUrls;
import java.text.Normalizer;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deterministic checks on whatever an AI provider returned (docs/PRD.md FR-3.3, ADR-012).
 * The model never gets the benefit of the doubt:
 * <ol>
 *   <li><b>Evidence:</b> every value needs a quote that really appears in the email, and
 *       numbers must appear in their own quote ("minCgpa 0" quoting "CGPA 7.0" is rejected).</li>
 *   <li><b>Ranges and formats:</b> CGPA 0–10, percentages 0–100, plausible salaries, dates
 *       in a sensible window, http(s) links only.</li>
 * </ol>
 * A value that fails is set to {@code null} and reported as a {@link ValidationIssue}. It is
 * never corrected by guessing.
 */
public final class ExtractionValidator {

    static final BigDecimal PAISE_PER_LPA = BigDecimal.valueOf(10_000_000);
    private static final BigDecimal PAISE_PER_RUPEE = BigDecimal.valueOf(100);
    private static final Pattern NUMBER = Pattern.compile("(?i)(\\d[\\d,]*(?:\\.\\d+)?)(\\s*k\\b)?");
    private static final Pattern ZERO_WORD = Pattern.compile(
            "(?i)\\b(?:no|nil|zero|none|not\\s+allowed|without|not\\s+have\\s+any)\\b");
    private static final Pattern DATE_ONLY = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final int MAX_LIST = 30;

    private final ZoneId defaultZone;

    public ExtractionValidator(ZoneId defaultZone) {
        this.defaultZone = defaultZone;
    }

    public record Result(ValidatedOpportunity opportunity, List<ValidationIssue> issues) {
    }

    public Result validate(int index, RawOpportunity raw, String sourceText, Instant receivedAt) {
        Check c = new Check(index, raw.evidence() == null ? Map.of() : raw.evidence(), normalize(sourceText));

        String company = c.text("companyName", raw.companyName(), 200);
        if (company == null) {
            c.issue("companyName", ValidationIssue.MISSING_COMPANY, "No company name was found, so no opportunity was created.");
        }
        String website = c.url("companyWebsite", raw.companyWebsite());
        String title = c.text("jobTitle", raw.jobTitle(), 200);
        EmploymentType type = c.employmentType(raw.employmentType());

        Long ctcPaise = c.ctc(raw.ctc());
        Long stipendPaise = c.stipend(raw.stipend());
        String compensationRaw = joinNonNull(ctcPaise == null ? null : raw.ctc().rawText(),
                stipendPaise == null ? null : raw.stipend().rawText());

        BigDecimal minCgpa = c.decimal("minCgpa", raw.minCgpa(), BigDecimal.ZERO, BigDecimal.TEN);
        BigDecimal min10 = c.decimal("minClass10Pct", raw.minClass10Pct(), BigDecimal.ZERO, BigDecimal.valueOf(100));
        BigDecimal min12 = c.decimal("minClass12Pct", raw.minClass12Pct(), BigDecimal.ZERO, BigDecimal.valueOf(100));
        Integer maxActive = c.backlogs("maxActiveBacklogs", raw.maxActiveBacklogs());
        Integer maxHistorical = c.backlogs("maxHistoricalBacklogs", raw.maxHistoricalBacklogs());
        List<String> branches = c.textList("eligibleBranchesRaw", raw.eligibleBranchesRaw(), 300);
        List<Integer> years = c.years(raw.gradYears(), receivedAt);
        List<String> mandatory = c.textList("mandatorySkills", raw.mandatorySkills(), 80);
        List<String> preferred = c.textList("preferredSkills", raw.preferredSkills(), 80);

        Deadline deadline = c.deadline(raw.registrationDeadline(), Boolean.TRUE.equals(raw.deadlineTimezoneStated()), receivedAt);
        String link = c.url("registrationLink", raw.registrationLink());
        String bond = c.text("bondDetailsRaw", raw.bondDetailsRaw(), 500);
        String extra = c.text("extraConditionsRaw", raw.extraConditionsRaw(), 1000);

        ValidatedOpportunity opportunity = new ValidatedOpportunity(company, website, title, type, ctcPaise, stipendPaise,
                compensationRaw, minCgpa, min10, min12, branches, years, maxActive, maxHistorical, mandatory, preferred,
                deadline == null ? null : deadline.at(), deadline != null && deadline.timeStated(),
                deadline != null && deadline.timezoneStated(), link, bond, extra, Map.copyOf(c.accepted));
        return new Result(opportunity, List.copyOf(c.issues));
    }

    public record FollowUpResult(ValidatedFollowUp followUp, List<ValidationIssue> issues) {
    }

    /** Same deadline rules as for new opportunities: quote in the email, plausible window, zone flagged. */
    public FollowUpResult validateFollowUp(RawFollowUp raw, String sourceText, Instant receivedAt) {
        Check c = new Check(-1, raw.evidence() == null ? Map.of() : raw.evidence(), normalize(sourceText));
        Deadline deadline = c.deadline(raw.newDeadline(), Boolean.TRUE.equals(raw.deadlineTimezoneStated()), receivedAt);
        ValidatedFollowUp followUp = new ValidatedFollowUp(deadline == null ? null : deadline.at(),
                deadline != null && deadline.timeStated(), deadline != null && deadline.timezoneStated(), Map.copyOf(c.accepted));
        return new FollowUpResult(followUp, List.copyOf(c.issues));
    }

    private record Deadline(Instant at, boolean timeStated, boolean timezoneStated) {
    }

    /** Per-opportunity validation state: accepted evidence and the issues found so far. */
    private final class Check {
        private final int index;
        private final Map<String, String> evidence;
        private final String haystack;
        private final Map<String, String> accepted = new LinkedHashMap<>();
        private final List<ValidationIssue> issues = new ArrayList<>();

        Check(int index, Map<String, String> evidence, String haystack) {
            this.index = index;
            this.evidence = evidence;
            this.haystack = haystack;
        }

        void issue(String field, String code, String message) {
            issues.add(new ValidationIssue(index, field, code, message));
        }

        /** The value's quote must exist and appear in the email; on success it is kept for display. */
        boolean supported(String field) {
            String quote = evidence.get(field);
            if (quote == null || quote.isBlank() || !haystack.contains(normalize(quote))) {
                issue(field, ValidationIssue.UNSUPPORTED_BY_SOURCE, "The value is not backed by text in the email, so it was dropped.");
                return false;
            }
            accepted.put(field, quote.strip());
            return true;
        }

        /** Like {@link #supported} but also requires the number itself to appear in the quote. */
        boolean supportedNumber(String field, BigDecimal value, boolean zeroWordAllowed) {
            if (!supported(field)) {
                return false;
            }
            String quote = evidence.get(field);
            boolean ok = containsNumber(quote, value)
                    || zeroWordAllowed && value.signum() == 0 && ZERO_WORD.matcher(quote).find();
            if (!ok) {
                accepted.remove(field);
                issue(field, ValidationIssue.UNSUPPORTED_BY_SOURCE, "The number " + value.toPlainString()
                        + " does not appear in the quoted text, so it was dropped.");
            }
            return ok;
        }

        String text(String field, String value, int maxLength) {
            if (value == null || value.isBlank()) {
                return null;
            }
            String clean = value.strip().replaceAll("\\s+", " ");
            if (clean.length() > maxLength) {
                issue(field, ValidationIssue.OUT_OF_RANGE, "Longer than " + maxLength + " characters.");
                return null;
            }
            return supported(field) ? clean : null;
        }

        List<String> textList(String field, List<String> values, int maxLength) {
            if (values == null || values.isEmpty()) {
                return null;
            }
            Set<String> seen = new LinkedHashSet<>();
            List<String> clean = new ArrayList<>();
            for (String value : values) {
                if (value == null || value.isBlank()) {
                    continue;
                }
                String v = value.strip().replaceAll("\\s+", " ");
                if (v.length() <= maxLength && clean.size() < MAX_LIST && seen.add(v.toLowerCase(Locale.ROOT))) {
                    clean.add(v);
                }
            }
            if (clean.isEmpty()) {
                return null;
            }
            return supported(field) ? List.copyOf(clean) : null;
        }

        BigDecimal decimal(String field, BigDecimal value, BigDecimal min, BigDecimal max) {
            if (value == null) {
                return null;
            }
            if (value.compareTo(min) < 0 || value.compareTo(max) > 0 || value.stripTrailingZeros().scale() > 2) {
                issue(field, ValidationIssue.OUT_OF_RANGE, "Must be between " + min + " and " + max + " with at most 2 decimals.");
                return null;
            }
            return supportedNumber(field, value, false) ? value.setScale(2) : null;
        }

        Integer backlogs(String field, Integer value) {
            if (value == null) {
                return null;
            }
            if (value < 0 || value > 20) {
                issue(field, ValidationIssue.OUT_OF_RANGE, "Must be between 0 and 20.");
                return null;
            }
            return supportedNumber(field, BigDecimal.valueOf(value), true) ? value : null;
        }

        List<Integer> years(List<Integer> values, Instant receivedAt) {
            if (values == null || values.isEmpty()) {
                return null;
            }
            int thisYear = LocalDate.ofInstant(receivedAt, defaultZone).getYear();
            List<Integer> clean = new ArrayList<>();
            for (Integer year : values) {
                if (year == null || year < thisYear - 1 || year > thisYear + 6) {
                    issue("gradYears", ValidationIssue.OUT_OF_RANGE, "Graduation year " + year + " is not plausible.");
                    return null;
                }
                if (!clean.contains(year)) {
                    clean.add(year);
                }
            }
            if (!supported("gradYears")) {
                return null;
            }
            for (Integer year : clean) {
                if (!containsNumber(evidence.get("gradYears"), BigDecimal.valueOf(year))) {
                    accepted.remove("gradYears");
                    issue("gradYears", ValidationIssue.UNSUPPORTED_BY_SOURCE, "Year " + year + " is not in the quoted text.");
                    return null;
                }
            }
            return List.copyOf(clean);
        }

        EmploymentType employmentType(String value) {
            if (value == null || value.isBlank()) {
                return null;
            }
            try {
                EmploymentType type = EmploymentType.valueOf(value.strip().toUpperCase(Locale.ROOT));
                return supported("employmentType") ? type : null;
            } catch (IllegalArgumentException e) {
                issue("employmentType", ValidationIssue.INVALID_FORMAT, "Unknown employment type.");
                return null;
            }
        }

        Long ctc(Compensation ctc) {
            if (ctc == null || ctc.amount() == null) {
                return null;
            }
            if (ctc.unit() == null) {
                issue("ctc", ValidationIssue.MISSING_UNIT, "The amount has no unit (LPA or per annum), so it was not used.");
                return null;
            }
            BigDecimal paise;
            switch (ctc.unit()) {
                case "LPA" -> {
                    if (outside(ctc.amount(), "0.5", "200")) {
                        issue("ctc", ValidationIssue.OUT_OF_RANGE, "CTC of " + ctc.amount().toPlainString() + " LPA is not plausible.");
                        return null;
                    }
                    paise = ctc.amount().multiply(PAISE_PER_LPA);
                }
                case "INR_PER_YEAR" -> {
                    if (outside(ctc.amount(), "50000", "200000000")) {
                        issue("ctc", ValidationIssue.OUT_OF_RANGE, "Annual CTC of ₹" + ctc.amount().toPlainString() + " is not plausible.");
                        return null;
                    }
                    paise = ctc.amount().multiply(PAISE_PER_RUPEE);
                }
                default -> {
                    issue("ctc", ValidationIssue.INVALID_FORMAT, "A CTC must be yearly.");
                    return null;
                }
            }
            return supportedNumber("ctc", ctc.amount(), false) ? toPaise(paise, "ctc") : null;
        }

        Long stipend(Compensation stipend) {
            if (stipend == null || stipend.amount() == null) {
                return null;
            }
            if (!"INR_PER_MONTH".equals(stipend.unit())) {
                issue("stipend", ValidationIssue.MISSING_UNIT, "The stipend is not stated per month, so it was not used.");
                return null;
            }
            if (outside(stipend.amount(), "1000", "500000")) {
                issue("stipend", ValidationIssue.OUT_OF_RANGE, "A monthly stipend of ₹" + stipend.amount().toPlainString()
                        + " is not plausible.");
                return null;
            }
            return supportedNumber("stipend", stipend.amount(), false)
                    ? toPaise(stipend.amount().multiply(PAISE_PER_RUPEE), "stipend") : null;
        }

        private Long toPaise(BigDecimal paise, String field) {
            try {
                return paise.setScale(0, java.math.RoundingMode.UNNECESSARY).longValueExact();
            } catch (ArithmeticException e) {
                issue(field, ValidationIssue.INVALID_FORMAT, "Amount has more precision than a paisa.");
                accepted.remove(field);
                return null;
            }
        }

        String url(String field, String value) {
            if (value == null || value.isBlank()) {
                return null;
            }
            String safe = safeUrl(value.strip());
            if (safe == null) {
                issue(field, ValidationIssue.INVALID_FORMAT, "Only plain http(s) links are kept.");
                return null;
            }
            return supported(field) ? safe : null;
        }

        Deadline deadline(String value, boolean timezoneStated, Instant receivedAt) {
            if (value == null || value.isBlank()) {
                return null;
            }
            String v = value.strip();
            Instant at;
            boolean timeStated;
            try {
                if (DATE_ONLY.matcher(v).matches()) {
                    // Date without a time: treat as the end of that day, and say so in the UI.
                    at = LocalDate.parse(v).atTime(LocalTime.of(23, 59)).atZone(defaultZone).toInstant();
                    timeStated = false;
                } else if (v.endsWith("Z") || v.matches(".*[+-]\\d{2}:\\d{2}$")) {
                    at = OffsetDateTime.parse(v).toInstant();
                    timeStated = true;
                    timezoneStated = true;
                } else {
                    at = LocalDateTime.parse(v).atZone(defaultZone).toInstant();
                    timeStated = true;
                }
            } catch (DateTimeParseException e) {
                issue("registrationDeadline", ValidationIssue.INVALID_FORMAT, "Not a valid date.");
                return null;
            }
            if (at.isBefore(receivedAt.minus(Duration.ofDays(60))) || at.isAfter(receivedAt.plus(Duration.ofDays(400)))) {
                issue("registrationDeadline", ValidationIssue.OUT_OF_RANGE, "The deadline is implausibly far from the email's date.");
                return null;
            }
            if (!supported("registrationDeadline")) {
                return null;
            }
            if (timeStated && !timezoneStated) {
                issue("registrationDeadline", ValidationIssue.ASSUMED, "No time zone was stated; India Standard Time was assumed.");
            }
            return new Deadline(at, timeStated, timezoneStated);
        }
    }

    // ---------------------------------------------------------------- helpers
    /** Case, Unicode quote/dash and whitespace differences must not break evidence matching. */
    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return Normalizer.normalize(text, Normalizer.Form.NFKC)
                .replaceAll("[\\u2018\\u2019\\u201B]", "'")
                .replaceAll("[\\u201C\\u201D]", "\"")
                .replaceAll("[\\u2013\\u2014]", "-")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .strip();
    }

    static boolean containsNumber(String quote, BigDecimal value) {
        if (quote == null) {
            return false;
        }
        Matcher m = NUMBER.matcher(quote);
        while (m.find()) {
            BigDecimal n = new BigDecimal(m.group(1).replace(",", ""));
            if (m.group(2) != null) {
                n = n.multiply(BigDecimal.valueOf(1000));
            }
            if (n.compareTo(value) == 0) {
                return true;
            }
        }
        return false;
    }

    /** http(s) only, a host, no embedded credentials, at most 2000 characters. Never fetched. */
    static String safeUrl(String value) {
        return SafeUrls.httpOrNull(value);
    }

    private static boolean outside(BigDecimal value, String min, String max) {
        return value.compareTo(new BigDecimal(min)) < 0 || value.compareTo(new BigDecimal(max)) > 0;
    }

    private static String joinNonNull(String a, String b) {
        if (a == null) {
            return b;
        }
        return b == null ? a : a + " · " + b;
    }
}
