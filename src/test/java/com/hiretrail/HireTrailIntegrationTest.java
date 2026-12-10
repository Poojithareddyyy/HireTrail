package com.hiretrail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.*;
import com.hiretrail.security.TokenService;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HireTrailIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JwtEncoder encoder;

    private static final String PASSWORD = "FictionalTestPassword1";
    private static final Path UPLOADS = temporaryDirectory();
    private static final String DATE = LocalDate.now(ZoneOffset.UTC).minusDays(2).toString();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("hiretrail.jwt-secret", () -> UUID.randomUUID().toString());
        registry.add("hiretrail.upload-dir", UPLOADS::toString);
        String db = System.getenv("TEST_DB_URL");
        if (db != null && !db.isBlank()) {
            registry.add("spring.datasource.url", () -> db);
            registry.add("spring.datasource.username", () -> System.getenv("TEST_DB_USER"));
            registry.add("spring.datasource.password", () -> System.getenv("TEST_DB_PASSWORD"));
            registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        }
    }

    @Test
    void authenticationSeparatesMvcSessionFromApiBearerAndValidatesJwt() throws Exception {
        String email = register("Auth");
        mvc.perform(request(post("/api/auth/register"), null, Map.of("email", email.toUpperCase(Locale.ROOT),
            "name", "Duplicate", "password", PASSWORD))).andExpect(status().isConflict());
        mvc.perform(request(post("/api/auth/login"), null, Map.of("email", email, "password", "incorrect")))
            .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.fieldErrors").isMap());

        var result = mvc.perform(formLogin("/login").user(email).password(PASSWORD))
            .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/dashboard")).andReturn();
        var session = (MockHttpSession) result.getRequest().getSession(false);
        mvc.perform(get("/dashboard").session(session)).andExpect(status().isOk()).andExpect(view().name("dashboard"))
            .andExpect(model().attributeExists("summary", "upcomingInterviews"))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("Search overview")));
        mvc.perform(get("/api/me").session(session)).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/token").session(session)).andExpect(status().isForbidden());
        String token = body(mvc.perform(post("/auth/token").session(session).with(csrf()))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store")).andReturn()).get("token").asText();
        long userId = body(mvc.perform(request(get("/api/me"), token, null)).andExpect(status().isOk())
            .andExpect(jsonPath("$.passwordHash").doesNotExist()).andReturn()).get("id").asLong();
        String mvcSessionId = session.getId();
        mvc.perform(request(get("/api/me").session(session), token, null)).andExpect(status().isOk());
        assertThat(session.getId()).isEqualTo(mvcSessionId);
        String expired = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
            JwtClaimsSet.builder().issuer(TokenService.ISSUER).subject(Long.toString(userId))
                .issuedAt(Instant.now().minusSeconds(900)).expiresAt(Instant.now().minusSeconds(1)).build())).getTokenValue();
        int signature = token.lastIndexOf('.') + 1;
        String tampered = token.substring(0, signature) + (token.charAt(signature) == 'a' ? 'b' : 'a')
            + token.substring(signature + 1);
        for (String invalid : List.of("invalid", expired, tampered)) {
            mvc.perform(request(get("/api/me"), invalid, null)).andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/logout").session(session).with(csrf())).andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    void applicationCrudHistoryPaginationAndCohortRules() throws Exception {
        String token = account("Tracker");
        mvc.perform(request(get("/api/dashboard"), token, null)).andExpect(jsonPath("$.total").value(0))
            .andExpect(jsonPath("$.rates.shortlist").value(0));
        mvc.perform(request(post("/api/applications"), token, Map.of("company", "Incomplete")))
            .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.role").exists());
        mvc.perform(request(post("/api/applications"), token,
            Map.of("company", "Acme", "role", "Dev", "source", "REFERRAL", "appliedDate", "2026-02-31")))
            .andExpect(status().isBadRequest());

        long id = create(token, "Acme", "Java developer");
        String path = "/api/applications/" + id;
        Map<String, Object> duplicate = form("  ACME  ", " JAVA   developer ");
        mvc.perform(request(post("/api/applications"), token, duplicate)).andExpect(status().isConflict());
        duplicate.put("allowDuplicate", true);
        mvc.perform(request(post("/api/applications"), token, duplicate)).andExpect(status().isCreated());
        for (String stage : List.of("SHORTLISTED", "TECHNICAL_INTERVIEW", "TECHNICAL_INTERVIEW", "SHORTLISTED", "REJECTED")) {
            mvc.perform(request(patch(path + "/status"), token, Map.of("status", stage, "note", "Recorded")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(stage));
        }
        JsonNode trail = body(mvc.perform(request(get(path + "/history"), token, null))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(5)).andReturn());
        assertThat(trail.toString()).doesNotContain("ASSESSMENT");
        mvc.perform(request(put(path), token, form("Acme", "Java engineer"))).andExpect(status().isOk());
        mvc.perform(request(get("/api/applications").param("q", "engineer").param("source", "REFERRAL")
            .param("status", "REJECTED").param("size", "1"), token, null)).andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].role").value("Java engineer"))
            .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(request(get("/api/applications").param("q", "%"), token, null))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(request(get("/api/applications").param("page", "1").param("size", "1"), token, null))
            .andExpect(jsonPath("$.totalPages").value(2)).andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(request(get("/api/applications").param("metric", "shortlisted"), token, null))
            .andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(request(get("/api/analytics"), token, null)).andExpect(status().isOk())
            .andExpect(jsonPath("$.total").value(2)).andExpect(jsonPath("$.everShortlisted").value(1))
            .andExpect(jsonPath("$.rates.shortlist").value(50)).andExpect(jsonPath("$.currentStatusCounts.REJECTED").value(1))
            .andExpect(jsonPath("$.lastStageBeforeRejection.SHORTLISTED").value(1));
        mvc.perform(request(delete(path), token, null)).andExpect(status().isNoContent());
        mvc.perform(request(get(path), token, null)).andExpect(status().isNotFound());
        mvc.perform(request(get("/api/dashboard"), token, null)).andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.everShortlisted").value(0));
    }

    @Test
    void roundsQuestionsResumesFollowUpsAndCrossAccountAccess() throws Exception {
        String a = account("Owner");
        String b = account("Other");
        long id = create(a, "Fictional Acme", "Backend developer");
        String app = "/api/applications/" + id;
        String when = Instant.now().plus(Duration.ofDays(4)).toString();
        var form = Map.of("roundName", "Technical", "scheduledAt", when, "mode", "ONLINE");
        long roundId = body(mvc.perform(request(post(app + "/interviews"), a, form))
            .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        String round = "/api/interviews/" + roundId;
        mvc.perform(request(get("/api/dashboard").param("source", "LINKEDIN"), a, null))
            .andExpect(jsonPath("$.total").value(0)).andExpect(jsonPath("$.upcomingCount").value(1));
        mvc.perform(request(patch(round), a, Map.of("state", "COMPLETED"))).andExpect(status().isOk());
        var questionForm = Map.of("topic", "Spring", "question", "How does MVC route a request?", "answer", "Handler mappings.");
        long questionId = body(mvc.perform(request(post(round + "/questions"), a, questionForm))
            .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        mvc.perform(request(get("/api/questions").param("q", "backend").param("topic", "spring"), a, null))
            .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(request(put("/api/questions/" + questionId), a, questionForm)).andExpect(status().isOk());
        mvc.perform(request(get("/api/dashboard"), a, null)).andExpect(jsonPath("$.interviewed").value(1))
            .andExpect(jsonPath("$.upcomingCount").value(0));
        mvc.perform(request(patch(app + "/follow-up"), a, Map.of("date", DATE))).andExpect(status().isOk());
        mvc.perform(request(get("/api/action-center"), a, null)).andExpect(jsonPath("$.overdue[0].id").value(id));
        mvc.perform(request(patch(app + "/follow-up"), a, Map.of("completed", true))).andExpect(status().isOk());
        mvc.perform(request(get("/api/follow-ups"), a, null)).andExpect(jsonPath("$.length()").value(0));

        byte[] pdf = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile bad = new MockMultipartFile("file", "fake.pdf", "application/pdf", "not PDF".getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/resumes").file(bad).param("label", "Bad")
            .header("Authorization", "Bearer " + a)).andExpect(status().isBadRequest());
        MockMultipartFile file = new MockMultipartFile("file", "../../resume.pdf", "application/pdf", pdf);
        long resumeId = body(mvc.perform(multipart("/api/resumes").file(file).param("label", "Backend v1")
            .header("Authorization", "Bearer " + a)).andExpect(status().isCreated()).andReturn()).get("id").asLong();
        String resume = "/api/resumes/" + resumeId;
        Map<String, Object> withResume = form("Fictional Acme", "Backend developer");
        withResume.put("resumeId", resumeId);
        mvc.perform(request(put(app), a, withResume)).andExpect(status().isOk()).andExpect(jsonPath("$.resumeId").value(resumeId));
        mvc.perform(request(get(resume + "/download"), a, null)).andExpect(status().isOk())
            .andExpect(content().bytes(pdf)).andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("attachment")));
        mvc.perform(request(delete(resume), a, null)).andExpect(status().isConflict());
        mvc.perform(request(post("/api/applications"), b, withResume)).andExpect(status().isNotFound());

        for (String path : List.of(app, app + "/history", app + "/interviews", round, round + "/questions", resume + "/download")) {
            mvc.perform(request(get(path), b, null)).andExpect(status().isNotFound());
        }
        for (String path : List.of(app, round, "/api/questions/" + questionId, resume)) {
            mvc.perform(request(delete(path), b, null)).andExpect(status().isNotFound());
        }
        mvc.perform(request(put(app), b, withResume)).andExpect(status().isNotFound());
        mvc.perform(request(patch(app + "/status"), b, Map.of("status", "SHORTLISTED"))).andExpect(status().isNotFound());
        mvc.perform(request(patch(app + "/follow-up"), b, Map.of("date", DATE))).andExpect(status().isNotFound());
        mvc.perform(request(post(app + "/interviews"), b, form)).andExpect(status().isNotFound());
        mvc.perform(request(patch(round), b, Map.of("state", "CANCELLED"))).andExpect(status().isNotFound());
        mvc.perform(request(put(round), b, form)).andExpect(status().isNotFound());
        mvc.perform(request(post(round + "/questions"), b, questionForm)).andExpect(status().isNotFound());
        mvc.perform(request(put("/api/questions/" + questionId), b, questionForm)).andExpect(status().isNotFound());
        mvc.perform(request(get("/api/questions").param("interviewId", String.valueOf(roundId)), b, null))
            .andExpect(status().isNotFound());
        mvc.perform(request(get("/api/resumes"), b, null)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(request(delete(app), a, null)).andExpect(status().isNoContent());
        mvc.perform(request(get(round), a, null)).andExpect(status().isNotFound());
        mvc.perform(request(get("/api/questions"), a, null)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(request(delete(resume), a, null)).andExpect(status().isNoContent());
    }

    @Test
    void quickCaptureIsReadOnlyAndFlagsUncertainValues() throws Exception {
        String token = account("Capture");
        mvc.perform(request(post("/api/quick-capture/preview"), token, Map.of("text",
            "Shortlisted for Java Developer at Acme. Technical interview on 15 December 2026 at 11:00 AM.")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.company").value("Acme"))
            .andExpect(jsonPath("$.role").value("Java Developer")).andExpect(jsonPath("$.status").value("SHORTLISTED"))
            .andExpect(jsonPath("$.interviewDate").value("2026-12-15")).andExpect(jsonPath("$.interviewTime").value("11:00:00"));
        mvc.perform(request(post("/api/quick-capture/preview"), token, Map.of("text", "Interview on 03/04/2026 at 10:00 AM IST.")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.interviewDate").isEmpty())
            .andExpect(jsonPath("$.interviewTime").isEmpty()).andExpect(jsonPath("$.indicators.company").exists());
        mvc.perform(request(post("/api/quick-capture/preview"), token, Map.of("text", "Interview on 31 February 2026 at 57:99.")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.interviewDate").isEmpty()).andExpect(jsonPath("$.interviewTime").isEmpty());
        mvc.perform(request(get("/api/dashboard"), token, null)).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void csvImportReferralsOffersAndWeeklyGoal() throws Exception {
        String owner = account("Planning");
        String other = account("Other planning");
        String header = "company,role,source,applied_date";
        String csv = String.join("\n", header, "Acme,Java Developer,REFERRAL," + DATE,
            "acme,java developer,REFERRAL," + DATE, "Bad Row,Developer,UNKNOWN,2026-02-31");
        JsonNode rows = body(mvc.perform(request(post("/api/applications/import/preview"), owner, Map.of("text", csv)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.rows[0].duplicate").value(false))
            .andExpect(jsonPath("$.rows[1].duplicate").value(true)).andExpect(jsonPath("$.rows[2].errors").isNotEmpty())
            .andReturn()).get("rows");
        mvc.perform(request(get("/api/dashboard"), owner, null)).andExpect(jsonPath("$.total").value(0));
        mvc.perform(request(post("/api/applications/import"), owner, Map.of("rows", List.of(rows.get(0).get("application"),
            rows.get(1).get("application"))))).andExpect(status().isConflict());
        mvc.perform(request(get("/api/dashboard"), owner, null)).andExpect(jsonPath("$.total").value(0));
        long appId = body(mvc.perform(request(post("/api/applications/import"), owner,
            Map.of("rows", List.of(rows.get(0).get("application"))))).andExpect(status().isCreated())
            .andReturn()).get(0).get("id").asLong();
        String offers = "/api/applications/" + appId + "/offers";
        var offer = Map.of("currency", "USD", "salaryAnnual", 95000, "location", "Remote");
        long offerId = body(mvc.perform(request(post(offers), owner, offer)).andExpect(status().isCreated())
            .andReturn()).get("id").asLong();
        mvc.perform(request(get(offers), other, null)).andExpect(status().isNotFound());
        mvc.perform(request(post(offers), other, offer)).andExpect(status().isNotFound());
        mvc.perform(request(get("/api/offers"), other, null)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(request(put("/api/offers/" + offerId), other, offer)).andExpect(status().isNotFound());
        mvc.perform(request(delete("/api/offers/" + offerId), other, null)).andExpect(status().isNotFound());
        mvc.perform(request(get(offers), owner, null)).andExpect(jsonPath("$[0].salaryAnnual").value(95000));
        mvc.perform(request(put("/api/offers/" + offerId), owner, offer)).andExpect(status().isOk());
        mvc.perform(request(delete("/api/offers/" + offerId), owner, null)).andExpect(status().isNoContent());

        var referral = Map.of("company", "Nova Fictional", "contactName", "Fictional Contact", "contactDate", DATE);
        long referralId = body(mvc.perform(request(post("/api/referrals"), owner, referral))
            .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        String referralPath = "/api/referrals/" + referralId;
        mvc.perform(request(get("/api/referrals"), other, null)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(request(put(referralPath), other, referral)).andExpect(status().isNotFound());
        mvc.perform(request(delete(referralPath), other, null)).andExpect(status().isNotFound());
        mvc.perform(request(put(referralPath), owner, referral)).andExpect(status().isOk());
        mvc.perform(request(delete(referralPath), owner, null)).andExpect(status().isNoContent());

        mvc.perform(request(patch("/api/me/preferences"), owner, Map.of("timezone", "Asia/Kolkata", "weeklyGoal", 5)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.weeklyGoal").value(5));
        mvc.perform(request(get("/api/action-center"), owner, null)).andExpect(jsonPath("$.weeklyGoal.target").value(5));
    }

    private String register(String name) throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        mvc.perform(request(post("/api/auth/register"), null, Map.of("email", email, "name", name, "password", PASSWORD)))
            .andExpect(status().isCreated());
        return email;
    }

    private String account(String name) throws Exception {
        String email = register(name);
        return body(mvc.perform(request(post("/api/auth/login"), null, Map.of("email", email, "password", PASSWORD)))
            .andExpect(status().isOk()).andReturn()).get("token").asText();
    }

    private long create(String token, String company, String role) throws Exception {
        return body(mvc.perform(request(post("/api/applications"), token, form(company, role)))
            .andExpect(status().isCreated()).andReturn()).get("id").asLong();
    }

    private Map<String, Object> form(String company, String role) {
        return new LinkedHashMap<>(Map.of("company", company, "role", role, "source", "REFERRAL", "appliedDate", DATE));
    }

    private MockHttpServletRequestBuilder request(MockHttpServletRequestBuilder builder, String token, Object body) throws Exception {
        if (token != null) builder.header("Authorization", "Bearer " + token);
        if (body != null) builder.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        return builder;
    }

    private JsonNode body(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsByteArray());
    }

    private static Path temporaryDirectory() {
        try { return Files.createTempDirectory("hiretrail-test-"); }
        catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
    }
}
