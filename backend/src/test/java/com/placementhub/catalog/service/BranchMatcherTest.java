package com.placementhub.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class BranchMatcherTest {

    @Test
    void mapsCodesAndFullNamesIncludingCompoundOnes() {
        var m = BranchMatcher.match(List.of("CSE, IT, AI & ML"));
        assertThat(m.codes()).containsExactlyInAnyOrder("CSE", "IT", "AIML");
        assertThat(m.unmatched()).isEmpty();

        m = BranchMatcher.match(List.of("Computer Science and Engineering, Electrical and Electronics, Mechanical"));
        assertThat(m.codes()).containsExactlyInAnyOrder("CSE", "EEE", "ME");
    }

    @Test
    void splitsSlashSeparatedCodesAndIgnoresDegreeNames() {
        var m = BranchMatcher.match(List.of("B.Tech (CSE/IT/ECE) only"));
        assertThat(m.codes()).containsExactlyInAnyOrder("CSE", "IT", "ECE");
        assertThat(m.unmatched()).isEmpty();
    }

    @Test
    void recognisesAllBranches() {
        assertThat(BranchMatcher.match(List.of("Open to all branches")).allBranches()).isTrue();
        assertThat(BranchMatcher.match(List.of("All branches")).allBranches()).isTrue();
    }

    @Test
    void keepsWhatItCannotMap() {
        var m = BranchMatcher.match(List.of("CSE, Instrumentation and Control, Textile"));
        assertThat(m.codes()).containsExactly("CSE");
        assertThat(m.unmatched()).containsExactly("Instrumentation", "Control", "Textile");
    }

    @Test
    void shortCodesOnlyMatchInCapitals() {
        // "it" in a sentence is not Information Technology
        var m = BranchMatcher.match(List.of("students who have it"));
        assertThat(m.codes()).isEmpty();
    }
}
