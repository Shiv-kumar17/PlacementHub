package com.placementhub.emailprocessing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

/**
 * Follow-up emails (FR-3.6) against real MySQL: deadline changes and cancellations are applied
 * to exactly one matching opportunity as recorded change events; anything ambiguous changes nothing.
 */
@Testcontainers(disabledWithoutDocker = true)
@Import({TestcontainersConfiguration.class, FixedClockConfig.class})
@SpringBootTest
@AutoConfigureMockMvc
class FollowUpIntegrationTest {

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

    private ResultActions paste(Cookie me, String subject, String body) throws Exception {
        return mvc.perform(post("/api/v1/emails/paste").cookie(me).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("subject", subject, "body", body))));
    }

    private ResultActions pasteFixture(Cookie me, String name) throws Exception {
        EmailFixtures.Fixture f = EmailFixtures.load(name);
        return paste(me, f.subject(), f.body());
    }

    private String firstOpportunityId(ResultActions result) throws Exception {
        JsonNode node = json.readTree(result.andReturn().getResponse().getContentAsString());
        return node.get("opportunities").get(0).get("id").asString();
    }

    private JsonNode detail(Cookie me, String id) throws Exception {
        return json.readTree(mvc.perform(get("/api/v1/opportunities/" + id).cookie(me)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    @Test
    void aDeadlineExtensionMovesTheDeadlineAndIsRecorded() throws Exception {
        Cookie me = studentWithProfile();
        String id = firstOpportunityId(pasteFixture(me, "02-internship-stipend-ppo.txt"));
        String before = detail(me, id).get("registrationDeadline").asString();

        pasteFixture(me, "08-deadline-extended.txt")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("EXTRACTED"))
                .andExpect(jsonPath("$.category").value("DEADLINE_CHANGE"))
                .andExpect(jsonPath("$.opportunities[0].id").value(id))
                .andExpect(jsonPath("$.opportunities[0].change").value("Deadline updated"))
                .andExpect(jsonPath("$.message").value("Updated the deadline for Orbitron Systems – SDE Intern to "
                        + "22 Dec 2026, 5:00 pm IST."));

        JsonNode after = detail(me, id);
        assertThat(after.get("registrationDeadline").asString()).isEqualTo("2026-12-22T11:30:00Z");
        assertThat(after.get("history")).hasSize(1);
        assertThat(after.get("history").get(0).get("type").asString()).isEqualTo("DEADLINE_CHANGED");
        assertThat(after.get("history").get(0).get("oldValue").asString()).isEqualTo(before);
        assertThat(after.get("history").get(0).get("newValue").asString()).isEqualTo("2026-12-22T11:30:00Z");
        assertThat(after.get("sources")).hasSize(2);
        mvc.perform(get("/api/v1/opportunities/" + id + "/history").cookie(me)).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void aCancellationMarksTheDriveCancelledOnce() throws Exception {
        Cookie me = studentWithProfile();
        String id = firstOpportunityId(pasteFixture(me, "01-full-time-standard.txt"));

        pasteFixture(me, "06-cancellation.txt")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.opportunities[0].change").value("Marked cancelled"));
        assertThat(detail(me, id).get("status").asString()).isEqualTo("CANCELLED");

        // A second, differently worded cancellation changes nothing new.
        EmailFixtures.Fixture f = EmailFixtures.load("06-cancellation.txt");
        paste(me, f.subject(), f.body() + "\nApologies for the inconvenience.")
                .andExpect(jsonPath("$.status").value("EXTRACTED"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("already marked as cancelled")));
        assertThat(detail(me, id).get("history")).hasSize(1);
    }

    @Test
    void anAmbiguousFollowUpChangesNothingUntilTheRoleIsNamed() throws Exception {
        Cookie me = studentWithProfile();
        EmailFixtures.Fixture f = EmailFixtures.load("01-full-time-standard.txt");
        String engineer = firstOpportunityId(paste(me, f.subject(), f.body()));
        String dataEngineer = firstOpportunityId(paste(me, f.subject().replace("Software Engineer", "Data Engineer"),
                f.body().replace("Software Engineer", "Data Engineer")));
        assertThat(dataEngineer).isNotEqualTo(engineer);

        pasteFixture(me, "06-cancellation.txt")
                .andExpect(jsonPath("$.status").value("NEEDS_REVIEW"))
                .andExpect(jsonPath("$.opportunities", hasSize(0)))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("doesn't say which role")));
        assertThat(detail(me, engineer).get("status").asString()).isEqualTo("OPEN");
        assertThat(detail(me, dataEngineer).get("status").asString()).isEqualTo("OPEN");

        paste(me, "Drive cancelled", "Please note the Nimbus Analytics Data Engineer drive has been cancelled.")
                .andExpect(jsonPath("$.opportunities[0].id").value(dataEngineer));
        assertThat(detail(me, dataEngineer).get("status").asString()).isEqualTo("CANCELLED");
        assertThat(detail(me, engineer).get("status").asString()).isEqualTo("OPEN");
    }

    @Test
    void aFollowUpAboutACompanyIDontHaveChangesNothingAndNeverTouchesOtherStudents() throws Exception {
        Cookie owner = studentWithProfile();
        String id = firstOpportunityId(pasteFixture(owner, "01-full-time-standard.txt"));
        Cookie other = studentWithProfile();

        pasteFixture(other, "06-cancellation.txt")
                .andExpect(jsonPath("$.status").value("NEEDS_REVIEW"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("doesn't name any company")));
        assertThat(detail(owner, id).get("status").asString()).isEqualTo("OPEN");
    }

    @Test
    void anExtensionWithoutANewDateLeavesTheDeadlineAlone() throws Exception {
        Cookie me = studentWithProfile();
        String id = firstOpportunityId(pasteFixture(me, "01-full-time-standard.txt"));
        paste(me, "Deadline extended", "The deadline for Nimbus Analytics registration has been extended. "
                + "New dates will be shared soon.")
                .andExpect(jsonPath("$.status").value("NEEDS_REVIEW"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("couldn't be read")));
        JsonNode after = detail(me, id);
        assertThat(after.get("registrationDeadline").asString()).isEqualTo("2026-12-15T12:30:00Z");
        assertThat(after.get("history")).isEmpty();
    }

    @Test
    void shortlistsAreLinkedAsUpdatesWithoutChangingAnything() throws Exception {
        Cookie me = studentWithProfile();
        String id = firstOpportunityId(pasteFixture(me, "01-full-time-standard.txt"));
        paste(me, "Shortlist for Nimbus Analytics", "The following students have been shortlisted for the "
                + "Nimbus Analytics online test: list attached.")
                .andExpect(jsonPath("$.category").value("SHORTLIST"))
                .andExpect(jsonPath("$.opportunities[0].change").value("Update linked"));
        JsonNode after = detail(me, id);
        assertThat(after.get("status").asString()).isEqualTo("OPEN");
        assertThat(after.get("history").get(0).get("type").asString()).isEqualTo("SHORTLIST_NOTICE");
    }
}
