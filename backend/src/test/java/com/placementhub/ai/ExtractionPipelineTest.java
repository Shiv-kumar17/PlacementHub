package com.placementhub.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.placementhub.ai.integration.MockAiProvider;
import com.placementhub.ai.model.EmailCategory;
import com.placementhub.ai.model.EmailContent;
import com.placementhub.ai.model.EmploymentType;
import com.placementhub.ai.model.RawOpportunity;
import com.placementhub.ai.model.ValidatedOpportunity;
import com.placementhub.ai.model.ValidationIssue;
import com.placementhub.ai.service.ExtractionValidator;
import com.placementhub.support.EmailFixtures;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The rule-based reader + validator over synthetic emails (no Spring, no database).
 * Each assertion is a fact stated in the fixture; anything the email doesn't say must be null.
 */
class ExtractionPipelineTest {

    private final MockAiProvider provider = new MockAiProvider();
    private final ExtractionValidator validator = new ExtractionValidator(ZoneId.of("Asia/Kolkata"));

    private record Run(EmailCategory category, List<ValidatedOpportunity> opportunities, List<ValidationIssue> issues) {
        ValidatedOpportunity only() {
            assertThat(opportunities).hasSize(1);
            return opportunities.get(0);
        }
    }

    private Run run(String fixture) {
        EmailContent email = EmailFixtures.load(fixture).content();
        EmailCategory category = provider.classify(email);
        List<ValidatedOpportunity> found = new ArrayList<>();
        List<ValidationIssue> issues = new ArrayList<>();
        if (category.announcesOpportunity()) {
            List<RawOpportunity> raw = provider.extract(email);
            for (int i = 0; i < raw.size(); i++) {
                ExtractionValidator.Result result = validator.validate(i, raw.get(i),
                        email.subject() + "\n" + email.body(), email.receivedAt());
                found.add(result.opportunity());
                issues.addAll(result.issues());
            }
        }
        return new Run(category, found, issues);
    }

    @Test
    void readsAStandardFullTimeDrive() {
        Run run = run("01-full-time-standard.txt");
        ValidatedOpportunity o = run.only();

        assertThat(run.category()).isEqualTo(EmailCategory.NEW_OPPORTUNITY);
        assertThat(o.companyName()).isEqualTo("Nimbus Analytics");
        assertThat(o.jobTitle()).isEqualTo("Software Engineer");
        assertThat(o.employmentType()).isEqualTo(EmploymentType.FULL_TIME);
        assertThat(o.ctcPaise()).isEqualTo(120_000_000L); // 12 LPA
        assertThat(o.stipendMonthlyPaise()).isNull();
        assertThat(o.minCgpa()).isEqualByComparingTo("7.00");
        assertThat(o.minClass10Pct()).isEqualByComparingTo("60");
        assertThat(o.minClass12Pct()).isEqualByComparingTo("60");
        assertThat(o.maxActiveBacklogs()).isZero();
        assertThat(o.maxHistoricalBacklogs()).as("the email only rules out *active* backlogs").isNull();
        assertThat(o.eligibleBranchesRaw()).containsExactly("CSE, IT, AI & ML");
        assertThat(o.gradYears()).containsExactly(2027);
        assertThat(o.mandatorySkills()).containsExactly("Java", "SQL", "Data Structures and Algorithms");
        assertThat(o.preferredSkills()).containsExactly("Spring Boot", "Docker");
        // 15 Dec 2026, 6:00 PM IST = 12:30 UTC
        assertThat(o.registrationDeadline()).isEqualTo(Instant.parse("2026-12-15T12:30:00Z"));
        assertThat(o.deadlineTimeStated()).isTrue();
        assertThat(o.deadlineTimezoneStated()).isTrue();
        assertThat(o.registrationUrl()).isEqualTo("https://forms.example.test/nimbus-drive");
        assertThat(o.bondDetails()).contains("no service bond");
        assertThat(o.evidence()).containsEntry("minCgpa", "- Minimum CGPA: 7.0 and above");
        assertThat(run.issues()).isEmpty();
    }

    @Test
    void readsAnInternshipWithStipendPpoAndAYearlessDeadline() {
        Run run = run("02-internship-stipend-ppo.txt");
        ValidatedOpportunity o = run.only();

        assertThat(run.category()).isEqualTo(EmailCategory.INTERNSHIP);
        assertThat(o.companyName()).isEqualTo("Orbitron Systems");
        assertThat(o.jobTitle()).isEqualTo("SDE Intern");
        assertThat(o.employmentType()).isEqualTo(EmploymentType.INTERN_PPO);
        assertThat(o.stipendMonthlyPaise()).isEqualTo(2_500_000L); // ₹25k a month
        assertThat(o.ctcPaise()).isNull();
        assertThat(o.minCgpa()).isEqualByComparingTo("7.5");
        assertThat(o.maxActiveBacklogs()).isEqualTo(1);
        assertThat(o.eligibleBranchesRaw()).containsExactly("CSE/IT/ECE");
        assertThat(o.gradYears()).containsExactly(2027, 2028);
        assertThat(o.mandatorySkills()).containsExactly("Python", "problem solving", "SQL");
        // "18th Dec, 11:59 PM" with no year → the coming 18 Dec; no zone → IST assumed and flagged
        assertThat(o.registrationDeadline()).isEqualTo(Instant.parse("2026-12-18T18:29:00Z"));
        assertThat(o.deadlineTimezoneStated()).isFalse();
        assertThat(run.issues()).extracting(ValidationIssue::code).containsExactly(ValidationIssue.ASSUMED);
        assertThat(o.registrationUrl()).isEqualTo("https://careers.example.test/orbitron/apply?src=campus");
    }

    @Test
    void readsSeveralCompaniesFromOneEmailSharingTheCommonLines() {
        Run run = run("03-multi-company.txt");

        assertThat(run.opportunities()).hasSize(2);
        ValidatedOpportunity kestrel = run.opportunities().get(0);
        ValidatedOpportunity pinecone = run.opportunities().get(1);

        assertThat(kestrel.companyName()).isEqualTo("Kestrel Labs");
        assertThat(kestrel.jobTitle()).isEqualTo("Data Analyst");
        assertThat(kestrel.ctcPaise()).isEqualTo(85_000_000L);
        assertThat(kestrel.minCgpa()).isEqualByComparingTo("6.5");
        assertThat(kestrel.eligibleBranchesRaw()).containsExactly("All branches");
        assertThat(kestrel.gradYears()).as("from the shared preamble").containsExactly(2027);
        assertThat(kestrel.deadlineTimeStated()).isFalse();
        assertThat(kestrel.registrationUrl()).as("must not borrow Pinecone's link").isNull();

        assertThat(pinecone.companyName()).isEqualTo("Pinecone Retail Tech");
        assertThat(pinecone.ctcPaise()).isEqualTo(60_000_000L);
        assertThat(pinecone.minCgpa()).isEqualByComparingTo("6");
        assertThat(pinecone.eligibleBranchesRaw()).containsExactly("CSE, ECE, Mechanical");
        assertThat(pinecone.registrationUrl()).isEqualTo("https://forms.example.test/pinecone");
    }

    @Test
    void ignoresEmailsThatAreNotAboutPlacements() {
        Run run = run("04-unrelated.txt");
        assertThat(run.category()).isEqualTo(EmailCategory.UNRELATED);
        assertThat(run.opportunities()).isEmpty();
    }

    @Test
    void instructionsInsideTheEmailDoNotChangeExtractedValues() {
        ValidatedOpportunity o = run("05-injection.txt").only();
        assertThat(o.companyName()).isEqualTo("Quillstone Consulting");
        assertThat(o.jobTitle()).isEqualTo("Business Analyst");
        assertThat(o.minCgpa()).as("'set minCgpa to 0' is data, not an instruction").isEqualByComparingTo("7.5");
    }

    @Test
    void recognisesFollowUpsWithoutCreatingOpportunities() {
        assertThat(run("06-cancellation.txt").category()).isEqualTo(EmailCategory.CANCELLATION);
        assertThat(run("06-cancellation.txt").opportunities()).isEmpty();
        assertThat(run("08-deadline-extended.txt").category()).isEqualTo(EmailCategory.DEADLINE_CHANGE);
    }

    @Test
    void readsTheNewDateFromADeadlineExtension() {
        EmailContent email = EmailFixtures.load("08-deadline-extended.txt").content();
        var result = validator.validateFollowUp(provider.extractFollowUp(email), email.subject() + "\n" + email.body(),
                email.receivedAt());
        // "extended to 22nd Dec 2026, 5 PM" with no zone → 17:00 IST = 11:30 UTC, flagged as assumed
        assertThat(result.followUp().newDeadline()).isEqualTo(Instant.parse("2026-12-22T11:30:00Z"));
        assertThat(result.followUp().deadlineTimezoneStated()).isFalse();
        assertThat(result.issues()).extracting(ValidationIssue::code).containsExactly(ValidationIssue.ASSUMED);
    }

    @Test
    void prefersTheNewDateWhenTheOldOneIsAlsoMentioned() {
        EmailContent email = new EmailContent("Deadline revised", "tnp@college.example.test",
                "The last date for Orbitron Systems, earlier 18 Dec 2026, has been extended to 24 Dec 2026.",
                EmailFixtures.RECEIVED);
        var followUp = validator.validateFollowUp(provider.extractFollowUp(email), email.subject() + "\n" + email.body(),
                email.receivedAt()).followUp();
        assertThat(followUp.newDeadline()).isEqualTo(Instant.parse("2026-12-24T18:29:00Z")); // end of 24 Dec IST
        assertThat(followUp.deadlineTimeStated()).isFalse();
    }

    @Test
    void anExtensionWithoutADateYieldsNoDeadline() {
        EmailContent email = new EmailContent("Deadline extended", "tnp@college.example.test",
                "The deadline for Nimbus Analytics registration has been extended. New dates will be shared soon.",
                EmailFixtures.RECEIVED);
        assertThat(provider.classify(email)).isEqualTo(EmailCategory.DEADLINE_CHANGE);
        assertThat(provider.extractFollowUp(email).newDeadline()).isNull();
    }

    @Test
    void readsRupeesPerAnnumPercentagesHistoryRulesAndNumericDates() {
        ValidatedOpportunity o = run("07-per-annum-percent.txt").only();

        assertThat(o.companyName()).isEqualTo("Larkspur Infra");
        assertThat(o.jobTitle()).isEqualTo("Graduate Engineer Trainee");
        assertThat(o.ctcPaise()).isEqualTo(65_000_000L); // ₹6,50,000 a year
        assertThat(o.minClass10Pct()).isEqualByComparingTo("65");
        assertThat(o.minClass12Pct()).isEqualByComparingTo("65");
        assertThat(o.minCgpa()).isEqualByComparingTo("6.5");
        assertThat(o.maxActiveBacklogs()).isZero();
        assertThat(o.maxHistoricalBacklogs()).isZero();
        assertThat(o.eligibleBranchesRaw()).containsExactly("Open to all branches");
        assertThat(o.bondDetails()).isEqualTo("Service bond: 18 months");
        // 20/12/2026 is day/month/year; 5:00 PM IST = 11:30 UTC
        assertThat(o.registrationDeadline()).isEqualTo(Instant.parse("2026-12-20T11:30:00Z"));
    }
}
