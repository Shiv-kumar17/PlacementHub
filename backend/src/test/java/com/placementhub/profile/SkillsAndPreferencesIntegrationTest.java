package com.placementhub.profile;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.placementhub.TestcontainersConfiguration;
import com.placementhub.support.TestAccounts;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Reference data, skills, certifications, preferences and career weights against real MySQL. */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SkillsAndPreferencesIntegrationTest {

    @Autowired
    MockMvc mvc;

    // ------------------------------------------------------------ reference data

    @Test
    void branchesAreSeededInDisplayOrder() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        mvc.perform(get("/api/v1/branches").cookie(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("CSE"))
                .andExpect(jsonPath("$[*].code", hasItems("IT", "ECE", "AIML", "OTHER")));
    }

    @Test
    void skillSearchMatchesNamesAndAliasesAndTreatsWildcardsLiterally() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        mvc.perform(get("/api/v1/skills").param("q", "java").cookie(me))
                .andExpect(jsonPath("$[*].name", hasItems("Java", "JavaScript")));
        mvc.perform(get("/api/v1/skills").param("q", "k8s").cookie(me))
                .andExpect(jsonPath("$[*].name", contains("Kubernetes")));
        mvc.perform(get("/api/v1/skills").param("q", "%").cookie(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void skillSearchRequiresQuery() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        mvc.perform(get("/api/v1/skills").param("q", "").cookie(me)).andExpect(status().isBadRequest());
    }

    // -------------------------------------------------------------------- skills

    @Test
    void skillsResolveAliasesAndAnyCase() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        putJson(me, "/api/v1/me/skills", """
                {"skills":[{"name":"js","proficiency":4},{"name":"SPRING BOOT","proficiency":3},
                           {"name":" cpp ","proficiency":2},{"name":"dsa","proficiency":5}]}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", hasItems("JavaScript", "Spring Boot", "C++",
                        "Data Structures and Algorithms")))
                .andExpect(jsonPath("$[?(@.name=='JavaScript')].proficiency", contains(4)));
    }

    @Test
    void unknownAndDuplicateSkillsAreRejectedWithTheirPosition() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        putJson(me, "/api/v1/me/skills", """
                {"skills":[{"name":"JavaScript","proficiency":4},{"name":"js","proficiency":2},
                           {"name":"Klingon","proficiency":3}]}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", contains("skills[1].name", "skills[2].name")));
    }

    @Test
    void proficiencyMustBeOneToFive() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        putJson(me, "/api/v1/me/skills", "{\"skills\":[{\"name\":\"Java\",\"proficiency\":6}]}")
                .andExpect(status().isBadRequest());
        putJson(me, "/api/v1/me/skills", "{\"skills\":[{\"name\":\"Java\",\"proficiency\":0}]}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void putReplacesTheWholeListAndOnlyForThisStudent() throws Exception {
        Cookie asha = TestAccounts.registerNewStudent(mvc);
        Cookie ravi = TestAccounts.registerNewStudent(mvc);
        putJson(asha, "/api/v1/me/skills", "{\"skills\":[{\"name\":\"Java\",\"proficiency\":4},{\"name\":\"SQL\",\"proficiency\":3}]}")
                .andExpect(status().isOk());
        putJson(ravi, "/api/v1/me/skills", "{\"skills\":[{\"name\":\"Python\",\"proficiency\":5}]}")
                .andExpect(status().isOk());
        putJson(asha, "/api/v1/me/skills", "{\"skills\":[{\"name\":\"React\",\"proficiency\":2}]}")
                .andExpect(jsonPath("$[*].name", contains("React")));

        mvc.perform(get("/api/v1/me/skills").cookie(ravi))
                .andExpect(jsonPath("$[*].name", contains("Python")));
    }

    // ------------------------------------------------------------ certifications

    @Test
    void certificationsValidateUrlAndDate() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        String tomorrow = LocalDate.now().plusDays(2).toString();
        putJson(me, "/api/v1/me/certifications", """
                {"certifications":[{"name":"Fake","credentialUrl":"javascript:alert(1)"},
                                   {"name":"Future","issuedOn":"%s"}]}""".formatted(tomorrow))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field",
                        contains("certifications[0].credentialUrl", "certifications[1].issuedOn")));

        putJson(me, "/api/v1/me/certifications", """
                {"certifications":[{"name":"Oracle Certified Associate, Java SE","issuer":"Oracle",
                                    "issuedOn":"2025-06-01","credentialUrl":"https://example.com/cred/123"}]}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].issuer").value("Oracle"));
        mvc.perform(get("/api/v1/me/certifications").cookie(me)).andExpect(jsonPath("$", hasSize(1)));
    }

    // --------------------------------------------------------------- preferences

    @Test
    void preferencesStartEmptyAndDeduplicateCaseInsensitively() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        mvc.perform(get("/api/v1/me/preferences").cookie(me))
                .andExpect(jsonPath("$.preferredRoles", hasSize(0)))
                .andExpect(jsonPath("$.version").value(nullValue()));

        putJson(me, "/api/v1/me/preferences", """
                {"preferredRoles":["Backend Developer","backend developer "," SDE "],
                 "preferredLocations":["Bengaluru","Pune"],
                 "expectedCtc":{"amountPaise":120000000,"currency":"INR"},
                 "careerGoals":"Grow into a backend engineer working on distributed systems."}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredRoles", contains("Backend Developer", "SDE")))
                .andExpect(jsonPath("$.expectedCtc.amountPaise").value(120000000))
                .andExpect(jsonPath("$.version").value(0));
    }

    @Test
    void preferencesRejectOtherCurrenciesAndTooManyItems() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        putJson(me, "/api/v1/me/preferences", "{\"expectedCtc\":{\"amountPaise\":100,\"currency\":\"USD\"}}")
                .andExpect(status().isBadRequest());
        putJson(me, "/api/v1/me/preferences",
                "{\"preferredLocations\":[\"a\",\"b\",\"c\",\"d\",\"e\",\"f\",\"g\",\"h\",\"i\",\"j\",\"k\"]}")
                .andExpect(status().isBadRequest());
    }

    // ------------------------------------------------------------ career weights

    @Test
    void weightsDefaultToFiveUntilCustomized() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        mvc.perform(get("/api/v1/me/career-weights").cookie(me))
                .andExpect(jsonPath("$.salary").value(5))
                .andExpect(jsonPath("$.techStack").value(5))
                .andExpect(jsonPath("$.customized").value(false));
    }

    @Test
    void allZeroWeightsAreA422AndOutOfRangeA400() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        putJson(me, "/api/v1/me/career-weights", weights(0, 0, 0))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.type").value("urn:placementhub:problem:business-rule"));
        putJson(me, "/api/v1/me/career-weights", weights(11, 5, 5)).andExpect(status().isBadRequest());
        putJson(me, "/api/v1/me/career-weights", weights(-1, 5, 5)).andExpect(status().isBadRequest());
    }

    @Test
    void customWeightsAreSaved() throws Exception {
        Cookie me = TestAccounts.registerNewStudent(mvc);
        putJson(me, "/api/v1/me/career-weights", weights(10, 0, 7))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.salary").value(10))
                .andExpect(jsonPath("$.careerGrowth").value(0))
                .andExpect(jsonPath("$.customized").value(true))
                .andExpect(jsonPath("$.preferredCompanyTypes", hasItems("PRODUCT", "GCC")));
        mvc.perform(get("/api/v1/me/career-weights").cookie(me))
                .andExpect(jsonPath("$.learning").value(7))
                .andExpect(jsonPath("$.version").value(0));
    }

    /** salary, careerGrowth and every other factor = {@code others}. */
    private static String weights(int salary, int careerGrowth, int others) {
        return """
                {"salary":%d,"careerGrowth":%d,"learning":%d,"workLifeBalance":%d,"jobSecurity":%d,
                 "companyType":%d,"jobRole":%d,"location":%d,"techStack":%d,"employmentConditions":%d,
                 "preferredCompanyTypes":["PRODUCT","GCC"]}"""
                .formatted(salary, careerGrowth, others, others, others, others, others, others, others, others);
    }

    private ResultActions putJson(Cookie session, String url, String body) throws Exception {
        return mvc.perform(put(url).cookie(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
