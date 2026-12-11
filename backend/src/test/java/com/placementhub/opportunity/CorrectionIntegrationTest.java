package com.placementhub.opportunity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.placementhub.TestcontainersConfiguration;
import com.placementhub.support.EmailFixtures;
import com.placementhub.support.FixedClockConfig;
import com.placementhub.support.TestAccounts;
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Student corrections (FR-3.5) against real MySQL: validation, versions, eligibility, and email-proofing. */
@Testcontainers(disabledWithoutDocker = true)
@Import({TestcontainersConfiguration.class, FixedClockConfig.class})
@SpringBootTest
@AutoConfigureMockMvc
class CorrectionIntegrationTest {

    private static final MediaType MERGE_PATCH = MediaType.parseMediaType("application/merge-patch+json");

    @Autowired
    MockMvc mvc;
    @Autowired
    JsonMapper json;

    private Cookie studentWithProfile() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        Map<String, Object> p = new HashMap<>();
        p.put("collegeName", "Example Institute of Technology");
        p.put("degree", "BTECH");
        p.put("branchCode", "CSE");
        p.put("graduationYear", 2027);
        p.put("currentSemester", 5);
        p.put("cgpa", new BigDecimal("8.10"));
        p.put("class10Percentage", new BigDecimal("88"));
        p.put("class12Percentage", new BigDecimal("81"));
        p.put("activeBacklogs", 0);
        p.put("historicalBacklogs", 0);
        mvc.perform(put("/api/v1/me/profile").cookie(me).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(p))).andExpect(status().isOk());
        return me;
    }

    private String pasteFixture(Cookie me, String name) throws Exception {
        EmailFixtures.Fixture f = EmailFixtures.load(name);
        return paste(me, f.subject(), f.body()).get("opportunities").get(0).get("id").asString();
    }

    private JsonNode paste(Cookie me, String subject, String body) throws Exception {
        return json.readTree(mvc.perform(post("/api/v1/emails/paste").cookie(me).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("subject", subject, "body", body))))
                .andReturn().getResponse().getContentAsString());
    }

    private JsonNode detail(Cookie me, String id) throws Exception {
        return json.readTree(mvc.perform(get("/api/v1/opportunities/" + id).cookie(me)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    /** PATCH with the current version unless the body already sets one. */
    private ResultActions correct(Cookie me, String id, Map<String, Object> fields) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>(fields);
        body.putIfAbsent("version", detail(me, id).get("version").intValue());
        return mvc.perform(patch("/api/v1/opportunities/" + id).cookie(me).with(csrf()).contentType(MERGE_PATCH)
                .content(json.writeValueAsString(body)));
    }

    private String verdict(Cookie me, String id) throws Exception {
        return json.readTree(mvc.perform(get("/api/v1/opportunities/" + id + "/eligibility").cookie(me))
                .andReturn().getResponse().getContentAsString()).get("verdict").asString();
    }

    @Test
    void correctingRequirementsIsRecordedAndRecalculatesEligibility() throws Exception {
        Cookie me = studentWithProfile();
        String id = pasteFixture(me, "01-full-time-standard.txt");

        correct(me, id, Map.of("minCgpa", 8.5))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requirements.minCgpa").value(8.5))
                .andExpect(jsonPath("$.overriddenFields", containsInAnyOrder("minCgpa")));
        assertThat(verdict(me, id)).isEqualTo("NOT_ELIGIBLE"); // CGPA 8.10 < 8.50

        correct(me, id, Map.of("minCgpa", 7, "eligibleBranches", java.util.List.of("ECE", "me")))
                .andExpect(jsonPath("$.requirements.eligibleBranches[*].code", containsInAnyOrder("ECE", "ME")))
                .andExpect(jsonPath("$.overriddenFields", containsInAnyOrder("minCgpa", "eligibleBranches")));
        assertThat(verdict(me, id)).isEqualTo("NOT_ELIGIBLE"); // now the branch rules this CSE student out
    }

    @Test
    void nullClearsAFieldAndAbsentFieldsStayAsTheyAre() throws Exception {
        Cookie me = studentWithProfile();
        String id = pasteFixture(me, "01-full-time-standard.txt");
        Map<String, Object> clear = new HashMap<>();
        clear.put("registrationUrl", null);
        correct(me, id, clear)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registrationUrl").doesNotExist())
                .andExpect(jsonPath("$.title").value("Software Engineer"))
                .andExpect(jsonPath("$.ctc.amountPaise").value(120_000_000));
    }

    @Test
    void reportsEveryInvalidFieldAndSavesNothing() throws Exception {
        Cookie me = studentWithProfile();
        String id = pasteFixture(me, "01-full-time-standard.txt");
        Map<String, Object> bad = new LinkedHashMap<>();
        bad.put("minCgpa", 11);
        bad.put("registrationUrl", "javascript:alert(1)");
        bad.put("eligibleBranches", java.util.List.of("XYZ"));
        bad.put("companyName", "Someone Else");
        correct(me, id, bad)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("minCgpa", "registrationUrl",
                        "eligibleBranches", "companyName")));
        JsonNode after = detail(me, id);
        assertThat(after.get("requirements").get("minCgpa").decimalValue()).isEqualByComparingTo("7.00");
        assertThat(after.get("overriddenFields")).isEmpty();
    }

    @Test
    void aStaleVersionIsRefusedAndVersionIsRequired() throws Exception {
        Cookie me = studentWithProfile();
        String id = pasteFixture(me, "01-full-time-standard.txt");
        int loaded = detail(me, id).get("version").intValue();
        correct(me, id, Map.of("version", loaded, "bondDetails", "No bond")).andExpect(status().isOk());
        correct(me, id, Map.of("version", loaded, "bondDetails", "1 year")).andExpect(status().isConflict());

        mvc.perform(patch("/api/v1/opportunities/" + id).cookie(me).with(csrf()).contentType(MERGE_PATCH)
                        .content("{\"bondDetails\":\"1 year\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("version"));
    }

    @Test
    void aCorrectedDeadlineSurvivesALaterExtensionEmail() throws Exception {
        Cookie me = studentWithProfile();
        String id = pasteFixture(me, "02-internship-stipend-ppo.txt");
        correct(me, id, Map.of("registrationDeadline", "2026-12-20T17:00:00+05:30")).andExpect(status().isOk());

        EmailFixtures.Fixture extension = EmailFixtures.load("08-deadline-extended.txt");
        JsonNode result = paste(me, extension.subject(), extension.body());
        assertThat(result.get("status").asString()).isEqualTo("EXTRACTED");
        assertThat(result.get("opportunities").get(0).get("change").asString()).isEqualTo("Your correction kept");

        JsonNode after = detail(me, id);
        assertThat(after.get("registrationDeadline").asString()).isEqualTo("2026-12-20T11:30:00Z");
        assertThat(after.get("history")).isEmpty();
    }

    @Test
    void aWronglyCancelledDriveCanBeReopenedAndStaysOpen() throws Exception {
        Cookie me = studentWithProfile();
        String id = pasteFixture(me, "01-full-time-standard.txt");
        EmailFixtures.Fixture cancellation = EmailFixtures.load("06-cancellation.txt");
        paste(me, cancellation.subject(), cancellation.body());
        assertThat(detail(me, id).get("status").asString()).isEqualTo("CANCELLED");

        correct(me, id, Map.of("status", "OPEN")).andExpect(jsonPath("$.status").value("OPEN"));
        JsonNode again = paste(me, cancellation.subject(), cancellation.body() + "\nReminder: this drive is off.");
        assertThat(again.get("opportunities").get(0).get("change").asString()).isEqualTo("Your correction kept");
        assertThat(detail(me, id).get("status").asString()).isEqualTo("OPEN");
    }

    @Test
    void anotherStudentCannotCorrectMyOpportunity() throws Exception {
        Cookie me = studentWithProfile();
        String id = pasteFixture(me, "01-full-time-standard.txt");
        Cookie other = studentWithProfile();
        mvc.perform(patch("/api/v1/opportunities/" + id).cookie(other).with(csrf()).contentType(MERGE_PATCH)
                        .content("{\"version\":0,\"minCgpa\":5}"))
                .andExpect(status().isNotFound());
        assertThat(detail(me, id).get("requirements").get("minCgpa").decimalValue()).isEqualByComparingTo("7.00");
    }
}
