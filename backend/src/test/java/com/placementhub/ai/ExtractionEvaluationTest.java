package com.placementhub.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.placementhub.ai.integration.MockAiProvider;
import com.placementhub.ai.model.EmailCategory;
import com.placementhub.ai.model.EmailContent;
import com.placementhub.ai.model.RawOpportunity;
import com.placementhub.ai.model.ValidatedFollowUp;
import com.placementhub.ai.model.ValidatedOpportunity;
import com.placementhub.ai.service.ExtractionValidator;
import com.placementhub.catalog.service.BranchMatcher;
import com.placementhub.company.service.CompanyService;
import com.placementhub.support.EmailFixtures;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Measures the email reader (provider + validator) against the labelled corpus in
 * {@code src/test/resources/emails} (see its README for the labelling rules and splits).
 *
 * <p>Per field: <b>correct</b> = right value; <b>wrong</b> = a different value (counts as both a
 * false positive and a false negative); <b>missed</b> = no value where the email states one;
 * <b>invented</b> = a value where the email states none. Precision = correct / values given;
 * recall = correct / values stated. The report goes to {@code target/extraction-evaluation.md}.
 *
 * <p>This is a measurement, not a target: the assertions only guard against regressions.
 */
class ExtractionEvaluationTest {

    static final List<String> FIELDS = List.of("companyName", "jobTitle", "employmentType", "ctcPaise",
            "stipendMonthlyPaise", "minCgpa", "minClass10Pct", "minClass12Pct", "maxActiveBacklogs", "maxHistoricalBacklogs",
            "branches", "gradYears", "mandatorySkills", "registrationDeadline", "registrationUrl", "followUp.newDeadline");

    private final MockAiProvider provider = new MockAiProvider();
    private final ExtractionValidator validator = new ExtractionValidator(ZoneId.of("Asia/Kolkata"));
    private final JsonMapper json = new JsonMapper();

    /** Counts for one field. */
    static final class Score {
        int tp;
        int fp;
        int fn;

        double precision() {
            return tp + fp == 0 ? Double.NaN : (double) tp / (tp + fp);
        }

        double recall() {
            return tp + fn == 0 ? Double.NaN : (double) tp / (tp + fn);
        }

        double f1() {
            double p = precision();
            double r = recall();
            return Double.isNaN(p) || Double.isNaN(r) || p + r == 0 ? Double.NaN : 2 * p * r / (p + r);
        }

        void add(Score other) {
            tp += other.tp;
            fp += other.fp;
            fn += other.fn;
        }
    }

    /** Totals for one split. */
    static final class SplitResult {
        int emails;
        int categoryExact;
        int categoryAction; // same action: create / apply follow-up / ignore
        int opportunityCount;
        final Map<String, Score> fields = new LinkedHashMap<>();
        final List<String> mistakes = new ArrayList<>();

        SplitResult() {
            FIELDS.forEach(f -> fields.put(f, new Score()));
        }

        Score overall() {
            Score total = new Score();
            fields.values().forEach(total::add);
            return total;
        }
    }

    @Test
    void measureTheReaderOnTheLabelledCorpus() throws IOException, URISyntaxException {
        Path dir = Paths.get(Objects.requireNonNull(getClass().getResource("/emails")).toURI());
        List<Path> labels;
        try (Stream<Path> files = Files.list(dir)) {
            labels = files.filter(p -> p.getFileName().toString().endsWith(".expected.json")).sorted().toList();
        }
        Map<String, SplitResult> splits = new LinkedHashMap<>();
        splits.put("tuning", new SplitResult());
        splits.put("held-out", new SplitResult());

        for (Path label : labels) {
            String name = label.getFileName().toString().replace(".expected.json", "");
            JsonNode gold = json.readTree(Files.readString(label));
            SplitResult split = splits.get(gold.get("split").asString());
            evaluate(name, EmailFixtures.load(name + ".txt").content(), gold, split);
        }

        String report = report(splits);
        Path out = Paths.get("target", "extraction-evaluation.md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, report);
        System.out.println(report);

        assertThat(splits.values().stream().mapToInt(s -> s.emails).sum()).isEqualTo(50);
        // Regression guards, set below the scores measured on 2026-12-11 (tuning F1 100%,
        // held-out F1 97%, held-out category 100%). Not a claim about real-world accuracy.
        SplitResult tuning = splits.get("tuning");
        SplitResult heldOut = splits.get("held-out");
        assertThat(tuning.overall().f1()).as("tuning field F1").isGreaterThanOrEqualTo(0.95);
        assertThat(heldOut.overall().f1()).as("held-out field F1").isGreaterThanOrEqualTo(0.90);
        assertThat((double) heldOut.categoryExact / heldOut.emails).as("held-out category accuracy").isGreaterThanOrEqualTo(0.90);
    }

    // ------------------------------------------------------------------ one email
    private void evaluate(String name, EmailContent email, JsonNode gold, SplitResult split) {
        split.emails++;
        EmailCategory category = provider.classify(email);
        String expectedCategory = gold.get("category").asString();
        if (category.name().equals(expectedCategory)) {
            split.categoryExact++;
        } else {
            split.mistakes.add(name + ": category expected " + expectedCategory + ", got " + category);
        }
        if (action(category).equals(action(EmailCategory.valueOf(expectedCategory)))) {
            split.categoryAction++;
        }

        String source = email.subjectOrEmpty() + "\n" + email.body();
        List<Map<String, String>> actual = new ArrayList<>();
        if (category.announcesOpportunity()) {
            List<RawOpportunity> raw = provider.extract(email);
            for (int i = 0; i < raw.size(); i++) {
                ValidatedOpportunity v = validator.validate(i, raw.get(i), source, email.receivedAt()).opportunity();
                if (v.companyName() != null) {
                    actual.add(canonical(v));
                }
            }
        }
        List<Map<String, String>> expected = new ArrayList<>();
        gold.get("opportunities").forEach(o -> expected.add(canonical(o)));
        if (actual.size() == expected.size()) {
            split.opportunityCount++;
        } else {
            split.mistakes.add(name + ": expected " + expected.size() + " opportunities, got " + actual.size());
        }
        for (int i = 0; i < Math.max(actual.size(), expected.size()); i++) {
            Map<String, String> a = i < actual.size() ? actual.get(i) : Map.of();
            Map<String, String> e = i < expected.size() ? expected.get(i) : Map.of();
            for (String field : FIELDS) {
                if (!field.startsWith("followUp.")) {
                    score(split, name + (expected.size() > 1 ? "#" + (i + 1) : ""), field, e.get(field), a.get(field));
                }
            }
        }

        String expectedDeadline = gold.has("followUp") ? gold.get("followUp").get("newDeadline").asString() : null;
        String actualDeadline = null;
        if (category == EmailCategory.DEADLINE_CHANGE) {
            ValidatedFollowUp f = validator.validateFollowUp(provider.extractFollowUp(email), source, email.receivedAt()).followUp();
            actualDeadline = f.newDeadline() == null ? null : f.newDeadline().toString();
        }
        if (expectedDeadline != null || actualDeadline != null) {
            score(split, name, "followUp.newDeadline", expectedDeadline, actualDeadline);
        }
    }

    private static void score(SplitResult split, String where, String field, String expected, String actual) {
        Score s = split.fields.get(field);
        if (expected != null && expected.equals(actual)) {
            s.tp++;
        } else if (expected != null && actual != null) {
            s.fp++;
            s.fn++;
            split.mistakes.add(where + ": " + field + " expected [" + expected + "], got [" + actual + "] (wrong)");
        } else if (expected != null) {
            s.fn++;
            split.mistakes.add(where + ": " + field + " expected [" + expected + "], got nothing (missed)");
        } else if (actual != null) {
            s.fp++;
            split.mistakes.add(where + ": " + field + " expected nothing, got [" + actual + "] (invented)");
        }
    }

    private static String action(EmailCategory c) {
        return c.announcesOpportunity() ? "create" : c.isFollowUp() ? "follow-up" : "ignore";
    }

    // ------------------------------------------------------------------ canonical forms
    private static Map<String, String> canonical(ValidatedOpportunity v) {
        Map<String, String> m = new LinkedHashMap<>();
        put(m, "companyName", CompanyService.normalize(v.companyName()));
        put(m, "jobTitle", title(v.jobTitle()));
        put(m, "employmentType", v.employmentType() == null ? null : v.employmentType().name());
        put(m, "ctcPaise", v.ctcPaise() == null ? null : v.ctcPaise().toString());
        put(m, "stipendMonthlyPaise", v.stipendMonthlyPaise() == null ? null : v.stipendMonthlyPaise().toString());
        put(m, "minCgpa", decimal(v.minCgpa()));
        put(m, "minClass10Pct", decimal(v.minClass10Pct()));
        put(m, "minClass12Pct", decimal(v.minClass12Pct()));
        put(m, "maxActiveBacklogs", v.maxActiveBacklogs() == null ? null : v.maxActiveBacklogs().toString());
        put(m, "maxHistoricalBacklogs", v.maxHistoricalBacklogs() == null ? null : v.maxHistoricalBacklogs().toString());
        BranchMatcher.Match branches = BranchMatcher.match(v.eligibleBranchesRaw());
        put(m, "branches", branches.allBranches() ? "ALL" : joinSorted(branches.codes(), Function.identity()));
        put(m, "gradYears", v.gradYears() == null ? null : joinSorted(v.gradYears(), String::valueOf));
        put(m, "mandatorySkills", v.mandatorySkills() == null ? null
                : joinSorted(v.mandatorySkills(), s -> s.toLowerCase(Locale.ROOT)));
        put(m, "registrationDeadline", v.registrationDeadline() == null ? null : v.registrationDeadline().toString());
        put(m, "registrationUrl", v.registrationUrl());
        return m;
    }

    private static Map<String, String> canonical(JsonNode o) {
        Map<String, String> m = new LinkedHashMap<>();
        put(m, "companyName", o.has("companyName") ? CompanyService.normalize(o.get("companyName").asString()) : null);
        put(m, "jobTitle", o.has("jobTitle") ? title(o.get("jobTitle").asString()) : null);
        for (String f : List.of("employmentType", "registrationDeadline", "registrationUrl")) {
            put(m, f, o.has(f) ? o.get(f).asString() : null);
        }
        for (String f : List.of("ctcPaise", "stipendMonthlyPaise", "maxActiveBacklogs", "maxHistoricalBacklogs")) {
            put(m, f, o.has(f) ? String.valueOf(o.get(f).longValue()) : null);
        }
        for (String f : List.of("minCgpa", "minClass10Pct", "minClass12Pct")) {
            put(m, f, o.has(f) ? decimal(new BigDecimal(o.get(f).asString())) : null);
        }
        if (o.has("branches")) {
            JsonNode b = o.get("branches");
            List<String> codes = new ArrayList<>();
            b.forEach(x -> codes.add(x.asString()));
            put(m, "branches", b.isString() ? b.asString() : joinSorted(codes, Function.identity()));
        }
        if (o.has("gradYears")) {
            List<Integer> years = new ArrayList<>();
            o.get("gradYears").forEach(y -> years.add(y.intValue()));
            put(m, "gradYears", joinSorted(years, String::valueOf));
        }
        if (o.has("mandatorySkills")) {
            List<String> skills = new ArrayList<>();
            o.get("mandatorySkills").forEach(s -> skills.add(s.asString().toLowerCase(Locale.ROOT)));
            put(m, "mandatorySkills", joinSorted(skills, Function.identity()));
        }
        return m;
    }

    private static void put(Map<String, String> m, String key, String value) {
        if (value != null && !value.isEmpty()) {
            m.put(key, value);
        }
    }

    private static String title(String t) {
        return t == null ? null : t.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
    }

    private static String decimal(BigDecimal d) {
        return d == null ? null : d.stripTrailingZeros().toPlainString();
    }

    private static <T> String joinSorted(java.util.Collection<T> items, Function<T, String> fn) {
        return items.isEmpty() ? null : items.stream().map(fn).sorted().collect(Collectors.joining(","));
    }

    // ------------------------------------------------------------------ report
    private static String report(Map<String, SplitResult> splits) {
        StringBuilder r = new StringBuilder("# Email reader evaluation (MockAiProvider, mock-rules-v1)\n\n");
        r.append("| Split | Emails | Category exact | Right action | Opportunity count | Field precision | Field recall | Field F1 |\n");
        r.append("|---|---|---|---|---|---|---|---|\n");
        splits.forEach((name, s) -> {
            Score o = s.overall();
            r.append("| ").append(name).append(" | ").append(s.emails)
                    .append(" | ").append(pct(s.categoryExact, s.emails))
                    .append(" | ").append(pct(s.categoryAction, s.emails))
                    .append(" | ").append(pct(s.opportunityCount, s.emails))
                    .append(" | ").append(pct(o.precision())).append(" | ").append(pct(o.recall()))
                    .append(" | ").append(pct(o.f1())).append(" |\n");
        });
        splits.forEach((name, s) -> {
            r.append("\n## Fields: ").append(name).append("\n\n| Field | Precision | Recall | F1 | correct / given / stated |\n|---|---|---|---|---|\n");
            s.fields.forEach((field, sc) -> r.append("| ").append(field).append(" | ").append(pct(sc.precision()))
                    .append(" | ").append(pct(sc.recall())).append(" | ").append(pct(sc.f1())).append(" | ")
                    .append(sc.tp).append(" / ").append(sc.tp + sc.fp).append(" / ").append(sc.tp + sc.fn).append(" |\n"));
        });
        SplitResult tuning = splits.get("tuning");
        r.append("\n## Mistakes on the tuning split (").append(tuning.mistakes.size()).append(")\n\n");
        tuning.mistakes.forEach(m -> r.append("- ").append(m).append('\n'));
        r.append("\n_Held-out mistakes are deliberately not listed, so the reader isn't tuned on them._\n");
        return r.toString();
    }

    private static String pct(int part, int whole) {
        return whole == 0 ? "n/a" : String.format(Locale.ROOT, "%.0f%%", 100.0 * part / whole);
    }

    private static String pct(double value) {
        return Double.isNaN(value) ? "n/a" : String.format(Locale.ROOT, "%.0f%%", 100 * value);
    }
}
