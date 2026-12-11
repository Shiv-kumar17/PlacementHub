package com.placementhub.eligibility.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.placementhub.eligibility.engine.EligibilityEngine.Evaluation;
import com.placementhub.eligibility.engine.EligibilityEngine.Outcome;
import com.placementhub.eligibility.engine.EligibilityEngine.RuleResult;
import com.placementhub.eligibility.engine.EligibilityEngine.StudentFacts;
import com.placementhub.eligibility.engine.EligibilityEngine.Verdict;
import com.placementhub.opportunity.dto.OpportunityDtos.RequirementsView;
import com.placementhub.opportunity.dto.OpportunityDtos.SkillNeed;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class EligibilityEngineTest {

    private static StudentFacts student(String cgpa, String class12, String diploma, String branch, int backlogs, int history,
            String... skills) {
        return new StudentFacts(new BigDecimal(cgpa), new BigDecimal("85"), class12 == null ? null : new BigDecimal(class12),
                diploma == null ? null : new BigDecimal(diploma), branch, branch + " name", 2027, backlogs, history,
                Set.of(skills), 3);
    }

    private static RequirementsView requires(String minCgpa, String min12, Integer maxActive, Integer maxHistory,
            boolean all, Set<String> branches, List<String> unmatched, Set<Integer> years, List<SkillNeed> skills,
            String extra) {
        return new RequirementsView(1L, "01J", minCgpa == null ? null : new BigDecimal(minCgpa).setScale(2), null,
                min12 == null ? null : new BigDecimal(min12), maxActive, maxHistory, all, branches, unmatched, years, skills, extra);
    }

    private static RequirementsView typical() {
        return requires("7.00", "60", 0, null, false, Set.of("CSE", "IT"), List.of(), Set.of(2027),
                List.of(new SkillNeed("Java", true)), null);
    }

    private static Outcome outcome(Evaluation e, String rule) {
        return e.rules().stream().filter(r -> r.rule().equals(rule)).map(RuleResult::outcome).findFirst().orElseThrow();
    }

    @ParameterizedTest(name = "CGPA {0} vs minimum 7.00 -> {1}")
    @CsvSource({"7.00, PASS", "7.01, PASS", "6.99, FAIL", "10.00, PASS", "0.00, FAIL"})
    void cgpaCutOffIsInclusiveAndExact(String cgpa, Outcome expected) {
        Evaluation e = EligibilityEngine.evaluate(student(cgpa, "80", null, "CSE", 0, 0, "java"), typical());
        assertThat(outcome(e, "MIN_CGPA")).isEqualTo(expected);
        assertThat(e.verdict()).isEqualTo(expected == Outcome.PASS ? Verdict.ELIGIBLE : Verdict.NOT_ELIGIBLE);
    }

    @Test
    void explainsEachRuleInPlainWords() {
        Evaluation e = EligibilityEngine.evaluate(student("7.42", "80", null, "CSE", 0, 1, "java"), typical());
        assertThat(e.rules()).extracting(RuleResult::reason).contains(
                "Your CGPA 7.42 meets the minimum of 7.00.",
                "For active backlogs, none are allowed and you have none.",
                "The email doesn't state a rule on past (including cleared) backlogs.");
    }

    @Test
    void anyFailBeatsUnknown() {
        Evaluation e = EligibilityEngine.evaluate(student("6.50", "80", null, "CSE", 0, 0), typical()); // also missing Java
        assertThat(outcome(e, "MANDATORY_SKILLS")).isEqualTo(Outcome.UNKNOWN);
        assertThat(e.verdict()).isEqualTo(Verdict.NOT_ELIGIBLE);
    }

    @Test
    void aSkillMissingFromTheProfileIsUncertainNotIneligible() {
        Evaluation e = EligibilityEngine.evaluate(student("8.00", "80", null, "CSE", 0, 0), typical());
        assertThat(outcome(e, "MANDATORY_SKILLS")).isEqualTo(Outcome.UNKNOWN);
        assertThat(e.verdict()).isEqualTo(Verdict.UNCERTAIN);
    }

    @Test
    void diplomaStudentAgainstAClass12CutOffIsUncertain() {
        Evaluation e = EligibilityEngine.evaluate(student("8.00", null, "78", "CSE", 0, 0, "java"), typical());
        assertThat(outcome(e, "CLASS_12")).isEqualTo(Outcome.UNKNOWN);
        assertThat(e.verdict()).isEqualTo(Verdict.UNCERTAIN);
    }

    @Test
    void branchRules() {
        var notListed = EligibilityEngine.evaluate(student("8.00", "80", null, "ME", 0, 0, "java"), typical());
        assertThat(outcome(notListed, "BRANCH")).isEqualTo(Outcome.FAIL);

        var unrecognisedName = requires("7.00", null, null, null, false, Set.of("CSE"), List.of("Production"),
                Set.of(), List.of(), null);
        assertThat(outcome(EligibilityEngine.evaluate(student("8.00", "80", null, "ME", 0, 0), unrecognisedName), "BRANCH"))
                .as("ME might be what the email calls 'Production'").isEqualTo(Outcome.UNKNOWN);

        var all = requires("7.00", null, null, null, true, Set.of(), List.of(), Set.of(), List.of(), null);
        assertThat(outcome(EligibilityEngine.evaluate(student("8.00", "80", null, "ME", 0, 0), all), "BRANCH"))
                .isEqualTo(Outcome.PASS);
    }

    @Test
    void backlogLimits() {
        var oneAllowed = requires(null, null, 1, 2, false, Set.of(), List.of(), Set.of(), List.of(), null);
        assertThat(EligibilityEngine.evaluate(student("8.00", "80", null, "CSE", 1, 2), oneAllowed).verdict())
                .isEqualTo(Verdict.ELIGIBLE);
        assertThat(EligibilityEngine.evaluate(student("8.00", "80", null, "CSE", 2, 2), oneAllowed).verdict())
                .isEqualTo(Verdict.NOT_ELIGIBLE);
        assertThat(EligibilityEngine.evaluate(student("8.00", "80", null, "CSE", 0, 3), oneAllowed).verdict())
                .isEqualTo(Verdict.NOT_ELIGIBLE);
    }

    @Test
    void wrongBatchIsIneligible() {
        var later = requires(null, null, null, null, false, Set.of(), List.of(), Set.of(2028), List.of(), null);
        assertThat(EligibilityEngine.evaluate(student("8.00", "80", null, "CSE", 0, 0), later).verdict())
                .isEqualTo(Verdict.NOT_ELIGIBLE);
    }

    @Test
    void anEmailWithNoCriteriaIsNeverSilentlyEligible() {
        var nothing = requires(null, null, null, null, false, Set.of(), List.of(), Set.of(), List.of(), null);
        Evaluation e = EligibilityEngine.evaluate(student("8.00", "80", null, "CSE", 0, 0), nothing);
        assertThat(e.rules()).extracting(RuleResult::outcome).containsOnly(Outcome.NOT_STATED);
        assertThat(e.verdict()).isEqualTo(Verdict.UNCERTAIN);
    }

    @Test
    void freeTextConditionsAlwaysNeedAHumanCheck() {
        var gap = requires("6.00", null, null, null, false, Set.of(), List.of(), Set.of(), List.of(), "No education gap allowed");
        Evaluation e = EligibilityEngine.evaluate(student("8.00", "80", null, "CSE", 0, 0), gap);
        assertThat(outcome(e, "EXTRA_CONDITIONS")).isEqualTo(Outcome.UNKNOWN);
        assertThat(e.verdict()).isEqualTo(Verdict.UNCERTAIN);
    }
}
