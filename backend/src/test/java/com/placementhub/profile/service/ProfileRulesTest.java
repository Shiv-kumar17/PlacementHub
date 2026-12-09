package com.placementhub.profile.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.placementhub.common.error.Errors.FieldIssue;
import com.placementhub.profile.domain.DegreeType;
import com.placementhub.profile.dto.CertificationDto;
import com.placementhub.profile.dto.ProfileRequest;
import com.placementhub.support.MutableClock;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ProfileRulesTest {

    // "Today" is 2026-12-09, so valid graduation years are 2016..2032.
    private final ProfileRules rules = new ProfileRules(new MutableClock(Instant.parse("2026-12-09T10:00:00Z")));

    @ParameterizedTest
    @CsvSource({"2016, true", "2015, false", "2032, true", "2033, false", "2027, true"})
    void graduationYearWindow(int year, boolean valid) {
        assertThat(fields(rules.check(request(year, "81.00", null, 0, 0, null))).contains("graduationYear"))
                .isEqualTo(!valid);
    }

    @Test
    void requiresClass12OrDiploma() {
        assertThat(fields(rules.check(request(2027, null, null, 0, 0, null)))).contains("class12Percentage");
        assertThat(rules.check(request(2027, null, "78.50", 0, 0, null))).as("diploma lateral entry").isEmpty();
    }

    @Test
    void historicalBacklogsIncludeActiveOnes() {
        assertThat(fields(rules.check(request(2027, "81.00", null, 2, 1, null)))).contains("historicalBacklogs");
        assertThat(rules.check(request(2027, "81.00", null, 2, 2, null))).isEmpty();
    }

    @Test
    void rejectsUnknownTimezone() {
        assertThat(fields(rules.check(request(2027, "81.00", null, 0, 0, "Mars/Olympus")))).contains("timezone");
        assertThat(rules.check(request(2027, "81.00", null, 0, 0, "Asia/Kolkata"))).isEmpty();
    }

    @Test
    void reportsAllProblemsAtOnce() {
        assertThat(fields(rules.check(request(1990, null, null, 3, 0, "bad/zone"))))
                .containsExactlyInAnyOrder("graduationYear", "class12Percentage", "historicalBacklogs", "timezone");
    }

    @Test
    void certificationCannotBeIssuedInTheFuture() {
        var future = new CertificationDto("AWS CCP", "Amazon", LocalDate.of(2026, 12, 10), null);
        var today = new CertificationDto("AWS CCP", "Amazon", LocalDate.of(2026, 12, 9), null);
        assertThat(fields(rules.check(List.of(today, future)))).containsExactly("certifications[1].issuedOn");
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", "data:text/html,hi", "ftp://example.com/c", "/relative/path",
            "https://", "not a url"})
    void rejectsUnsafeOrIncompleteUrls(String url) {
        assertThat(ProfileRules.isSafeHttpUrl(url)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://www.credly.com/badges/abc", "http://example.com", "HTTPS://Example.com/x?y=1"})
    void acceptsHttpUrls(String url) {
        assertThat(ProfileRules.isSafeHttpUrl(url)).isTrue();
    }

    private static ProfileRequest request(int gradYear, String class12, String diploma, int active, int historical,
            String timezone) {
        return new ProfileRequest("Example Institute", DegreeType.BTECH, "CSE", null, gradYear, 7,
                new BigDecimal("7.42"), new BigDecimal("88.40"),
                class12 == null ? null : new BigDecimal(class12), diploma == null ? null : new BigDecimal(diploma),
                active, historical, timezone, null);
    }

    private static List<String> fields(List<FieldIssue> issues) {
        return issues.stream().map(FieldIssue::field).toList();
    }
}
