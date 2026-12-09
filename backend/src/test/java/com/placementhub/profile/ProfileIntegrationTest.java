package com.placementhub.profile;

import static org.hamcrest.Matchers.hasItems;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.placementhub.TestcontainersConfiguration;
import com.placementhub.support.TestAccounts;
import jakarta.servlet.http.Cookie;
import java.time.Year;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.json.JsonMapper;

/** Academic profile against real MySQL: validation, boundaries, versions and user isolation. */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ProfileIntegrationTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    JsonMapper json;

    @Test
    void profileIsNotFoundUntilCreated() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        mvc.perform(get("/api/v1/me/profile").cookie(me))
                .andExpect(status().isNotFound());
    }

    @Test
    void createThenReadProfile() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);

        putProfile(me, validProfile())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.branchCode").value("CSE"))            // "cse" was normalized
                .andExpect(jsonPath("$.branchName").value("Computer Science and Engineering"))
                .andExpect(jsonPath("$.cgpa").value(7.42))
                .andExpect(jsonPath("$.timezone").value("Asia/Kolkata"))     // default applied
                .andExpect(jsonPath("$.version").value(0));

        mvc.perform(get("/api/v1/me/profile").cookie(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.collegeName").value("Example Institute of Technology"))
                .andExpect(jsonPath("$.class12Percentage").value(81.0))
                .andExpect(jsonPath("$.historicalBacklogs").value(1));
    }

    @ParameterizedTest(name = "cgpa {0} -> HTTP {1}")
    @CsvSource({"0.00, 200", "10.00, 200", "6.99, 200", "10.01, 400", "-0.01, 400", "7.425, 400"})
    void cgpaBoundaries(String cgpa, int expectedStatus) throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        Map<String, Object> body = validProfile();
        body.put("cgpa", new java.math.BigDecimal(cgpa));
        putProfile(me, body).andExpect(status().is(expectedStatus));
    }

    @ParameterizedTest(name = "class 10 {0}% -> HTTP {1}")
    @CsvSource({"0.00, 200", "100.00, 200", "100.01, 400", "-1, 400"})
    void percentageBoundaries(String percentage, int expectedStatus) throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        Map<String, Object> body = validProfile();
        body.put("class10Percentage", new java.math.BigDecimal(percentage));
        putProfile(me, body).andExpect(status().is(expectedStatus));
    }

    @Test
    void invalidAcademicProfileReportsEveryProblem() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        Map<String, Object> body = validProfile();
        body.put("branchCode", "XYZ");
        body.put("graduationYear", 1990);
        body.put("class12Percentage", null);
        body.put("activeBacklogs", 2);
        body.put("historicalBacklogs", 0);

        putProfile(me, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field",
                        hasItems("branchCode", "graduationYear", "class12Percentage", "historicalBacklogs")));
    }

    @Test
    void missingRequiredFieldsAreRejected() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        putProfile(me, Map.of("collegeName", "Only a name"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItems("degree", "branchCode", "cgpa", "graduationYear")));
    }

    @Test
    void staleVersionIsRejectedWith409() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        putProfile(me, validProfile()).andExpect(jsonPath("$.version").value(0));

        Map<String, Object> firstTab = validProfile();
        firstTab.put("version", 0);
        firstTab.put("cgpa", 8.10);
        putProfile(me, firstTab).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));

        Map<String, Object> secondTab = validProfile();   // still thinks it is editing version 0
        secondTab.put("version", 0);
        secondTab.put("cgpa", 9.00);
        putProfile(me, secondTab).andExpect(status().isConflict());

        mvc.perform(get("/api/v1/me/profile").cookie(me)).andExpect(jsonPath("$.cgpa").value(8.10));
    }

    @Test
    void studentsCannotSeeOrChangeEachOthersProfiles() throws Exception {
        Cookie asha = TestAccounts.registerNewStudent(mvc);
        Cookie ravi = TestAccounts.registerNewStudent(mvc);

        putProfile(asha, validProfile()).andExpect(status().isOk());
        mvc.perform(get("/api/v1/me/profile").cookie(ravi)).andExpect(status().isNotFound());

        Map<String, Object> raviProfile = validProfile();
        raviProfile.put("cgpa", 9.50);
        raviProfile.put("branchCode", "ECE");
        putProfile(ravi, raviProfile).andExpect(status().isOk());

        mvc.perform(get("/api/v1/me/profile").cookie(asha))
                .andExpect(jsonPath("$.cgpa").value(7.42))
                .andExpect(jsonPath("$.branchCode").value("CSE"));
    }

    @Test
    void profileEndpointsRequireSignIn() throws Exception {
        mvc.perform(get("/api/v1/me/profile")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/me/skills")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/branches")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/me/profile").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions putProfile(Cookie session, Map<String, Object> body) throws Exception {
        return mvc.perform(put("/api/v1/me/profile").cookie(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    static Map<String, Object> validProfile() {
        Map<String, Object> body = new HashMap<>();
        body.put("collegeName", "Example Institute of Technology");
        body.put("degree", "BTECH");
        body.put("branchCode", "cse");
        body.put("graduationYear", Year.now().getValue() + 1);
        body.put("currentSemester", 7);
        body.put("cgpa", 7.42);
        body.put("class10Percentage", 88.40);
        body.put("class12Percentage", 81.00);
        body.put("activeBacklogs", 0);
        body.put("historicalBacklogs", 1);
        return body;
    }
}
