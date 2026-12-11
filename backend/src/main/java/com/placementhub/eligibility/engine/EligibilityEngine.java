package com.placementhub.eligibility.engine;

import com.placementhub.opportunity.dto.OpportunityDtos.RequirementsView;
import com.placementhub.opportunity.dto.OpportunityDtos.SkillNeed;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * Pure rule engine (docs/PRD.md FR-4): no AI, no database, no guessing. Each rule compares one
 * stated requirement with the student's profile and explains itself in plain words.
 *
 * <ul>
 *   <li>{@code PASS}/{@code FAIL}: the email states the rule and the profile settles it.</li>
 *   <li>{@code UNKNOWN}: stated, but we cannot settle it (diploma vs class 12, a branch name we
 *       could not recognise, a skill not on the profile, free-text conditions).</li>
 *   <li>{@code NOT_STATED}: the email doesn't mention it; it does not affect the verdict (ADR-022).</li>
 * </ul>
 * Verdict: any FAIL → NOT_ELIGIBLE; else any UNKNOWN → UNCERTAIN; else ELIGIBLE, except that an
 * email stating no criteria at all is UNCERTAIN, never a silent ELIGIBLE.
 *
 * <p>Comparisons are inclusive ("7.0 and above" accepts exactly 7.00) on 2-decimal BigDecimals.
 */
public final class EligibilityEngine {

    public enum Outcome { PASS, FAIL, UNKNOWN, NOT_STATED }

    public enum Verdict { ELIGIBLE, NOT_ELIGIBLE, UNCERTAIN }

    public record RuleResult(String rule, Outcome outcome, String reason) {
    }

    public record Evaluation(Verdict verdict, List<RuleResult> rules) {
    }

    /** The profile facts the rules need. {@code skills} are lower-case canonical names. */
    public record StudentFacts(BigDecimal cgpa, BigDecimal class10, BigDecimal class12, BigDecimal diploma,
            String branchCode, String branchName, int graduationYear, int activeBacklogs, int historicalBacklogs,
            Set<String> skills, int profileVersion) {
    }

    private EligibilityEngine() {
    }

    public static Evaluation evaluate(StudentFacts s, RequirementsView r) {
        List<RuleResult> rules = new ArrayList<>();
        rules.add(minimum("MIN_CGPA", "CGPA", s.cgpa(), r.minCgpa(), false, "a CGPA cut-off"));
        rules.add(minimum("CLASS_10", "class 10 percentage", s.class10(), r.minClass10Pct(), true, "a class 10 cut-off"));
        rules.add(class12(s, r.minClass12Pct()));
        rules.add(branch(s, r));
        rules.add(graduationYear(s, r.gradYears()));
        rules.add(backlogs("ACTIVE_BACKLOGS", "active", s.activeBacklogs(), r.maxActiveBacklogs()));
        rules.add(backlogs("HISTORICAL_BACKLOGS", "past (including cleared)", s.historicalBacklogs(), r.maxHistoricalBacklogs()));
        rules.add(skills(s.skills(), r.mandatorySkills()));
        if (r.extraConditions() != null && !r.extraConditions().isBlank()) {
            rules.add(new RuleResult("EXTRA_CONDITIONS", Outcome.UNKNOWN, "Check this yourself: " + r.extraConditions()));
        }
        return new Evaluation(verdict(rules), List.copyOf(rules));
    }

    static Verdict verdict(List<RuleResult> rules) {
        if (rules.stream().anyMatch(r -> r.outcome() == Outcome.FAIL)) {
            return Verdict.NOT_ELIGIBLE;
        }
        if (rules.stream().anyMatch(r -> r.outcome() == Outcome.UNKNOWN)) {
            return Verdict.UNCERTAIN;
        }
        boolean anyStated = rules.stream().anyMatch(r -> r.outcome() == Outcome.PASS);
        return anyStated ? Verdict.ELIGIBLE : Verdict.UNCERTAIN;
    }

    private static RuleResult minimum(String rule, String label, BigDecimal yours, BigDecimal required, boolean percent,
            String notStated) {
        if (required == null) {
            return new RuleResult(rule, Outcome.NOT_STATED, "The email doesn't mention " + notStated + ".");
        }
        String need = fmt(required, percent);
        String have = fmt(yours, percent);
        return yours.compareTo(required) >= 0
                ? new RuleResult(rule, Outcome.PASS, "Your " + label + " " + have + " meets the minimum of " + need + ".")
                : new RuleResult(rule, Outcome.FAIL, "Your " + label + " " + have + " is below the minimum of " + need + ".");
    }

    private static RuleResult class12(StudentFacts s, BigDecimal required) {
        if (required == null) {
            return new RuleResult("CLASS_12", Outcome.NOT_STATED, "The email doesn't mention a class 12 cut-off.");
        }
        if (s.class12() == null) {
            String diploma = s.diploma() == null ? "" : " (yours: " + fmt(s.diploma(), true) + ")";
            return new RuleResult("CLASS_12", Outcome.UNKNOWN, "The email asks for " + fmt(required, true)
                    + " in class 12, and you entered a diploma instead" + diploma
                    + ". Check whether diploma marks are accepted.");
        }
        return minimum("CLASS_12", "class 12 percentage", s.class12(), required, true, "a class 12 cut-off");
    }

    private static RuleResult branch(StudentFacts s, RequirementsView r) {
        if (r.allBranches()) {
            return new RuleResult("BRANCH", Outcome.PASS, "Open to all branches.");
        }
        if (r.branchCodes().isEmpty() && r.unmatchedBranches().isEmpty()) {
            return new RuleResult("BRANCH", Outcome.NOT_STATED, "The email doesn't list eligible branches.");
        }
        String yours = s.branchName() + " (" + s.branchCode() + ")";
        if (r.branchCodes().contains(s.branchCode())) {
            return new RuleResult("BRANCH", Outcome.PASS, "Your branch, " + yours + ", is eligible.");
        }
        if (!r.unmatchedBranches().isEmpty()) {
            return new RuleResult("BRANCH", Outcome.UNKNOWN, "Your branch, " + yours + ", isn't in the list we recognised, "
                    + "but the email also mentions " + quoteList(r.unmatchedBranches()) + ". Check whether that includes you.");
        }
        return new RuleResult("BRANCH", Outcome.FAIL, "Your branch, " + yours + ", is not in the eligible list ("
                + String.join(", ", new TreeSet<>(r.branchCodes())) + ").");
    }

    private static RuleResult graduationYear(StudentFacts s, Set<Integer> years) {
        if (years.isEmpty()) {
            return new RuleResult("GRADUATION_YEAR", Outcome.NOT_STATED, "The email doesn't state which batch can apply.");
        }
        String allowed = String.join(", ", new TreeSet<>(years).stream().map(String::valueOf).toList());
        return years.contains(s.graduationYear())
                ? new RuleResult("GRADUATION_YEAR", Outcome.PASS, "Your batch, " + s.graduationYear() + ", can apply.")
                : new RuleResult("GRADUATION_YEAR", Outcome.FAIL, "Only the " + allowed + " batch can apply; you graduate in "
                        + s.graduationYear() + ".");
    }

    private static RuleResult backlogs(String rule, String kind, int yours, Integer max) {
        if (max == null) {
            return new RuleResult(rule, Outcome.NOT_STATED, "The email doesn't state a rule on " + kind + " backlogs.");
        }
        String allowed = max == 0 ? "none are allowed" : "up to " + max + " allowed";
        String have = yours == 0 ? "you have none" : "you have " + yours;
        return yours <= max
                ? new RuleResult(rule, Outcome.PASS, "For " + kind + " backlogs, " + allowed + " and " + have + ".")
                : new RuleResult(rule, Outcome.FAIL, "For " + kind + " backlogs, " + allowed + ", but " + have + ".");
    }

    private static RuleResult skills(Set<String> yours, List<SkillNeed> needs) {
        if (needs.isEmpty()) {
            return new RuleResult("MANDATORY_SKILLS", Outcome.NOT_STATED, "The email doesn't list required skills.");
        }
        List<String> missing = new ArrayList<>();
        List<String> unrecognised = new ArrayList<>();
        for (SkillNeed need : needs) {
            if (!need.inDictionary()) {
                unrecognised.add(need.name());
            } else if (!yours.contains(need.name().toLowerCase(Locale.ROOT))) {
                missing.add(need.name());
            }
        }
        if (missing.isEmpty() && unrecognised.isEmpty()) {
            return new RuleResult("MANDATORY_SKILLS", Outcome.PASS, "Your profile has every required skill: "
                    + String.join(", ", needs.stream().map(SkillNeed::name).toList()) + ".");
        }
        // A skill missing from the profile doesn't prove the student lacks it, so this is never FAIL.
        StringBuilder reason = new StringBuilder();
        if (!missing.isEmpty()) {
            reason.append("Not on your profile: ").append(String.join(", ", missing)).append(". Add them if you know them.");
        }
        if (!unrecognised.isEmpty()) {
            reason.append(reason.isEmpty() ? "" : " ").append("Also required, but not in our skills list: ")
                    .append(String.join(", ", unrecognised)).append(".");
        }
        return new RuleResult("MANDATORY_SKILLS", Outcome.UNKNOWN, reason.toString());
    }

    private static String fmt(BigDecimal value, boolean percent) {
        return percent
                ? value.stripTrailingZeros().toPlainString() + "%"
                : value.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }

    private static String quoteList(List<String> items) {
        return String.join(", ", items.stream().map(i -> "\"" + i + "\"").toList());
    }
}
