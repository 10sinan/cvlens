package com.cvlens.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.cvlens.model.ApplicationStatus;
import com.cvlens.model.JobApplication;
import com.cvlens.model.RoleName;
import com.cvlens.repository.JobApplicationRepository;
import com.cvlens.service.CandidateService;
import com.cvlens.service.HiringService;
import com.cvlens.service.UserService;
import com.cvlens.support.DatabaseCleaner;

/** İlan, CV ve başvuru akışı (G13-G15): Controller -> Service -> Repository -> H2. */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
class RecruitmentIntegrationTest {

    private static final String CANDIDATE = "ayse@example.com";
    private static final String HR = "ik@example.com";
    private static final String OTHER_HR = "baska-ik@example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DatabaseCleaner database;

    @Autowired
    private UserService users;

    @Autowired
    private HiringService hiring;

    @Autowired
    private CandidateService candidates;

    @Autowired
    private JobApplicationRepository applications;

    @Autowired
    private JdbcTemplate jdbc;

    private long postingId;
    private long cvId;

    @BeforeEach
    void setUp() {
        database.clean();
        users.register("Ayşe", CANDIDATE, "gizli-sifre-1", RoleName.ADAY);
        users.register("Can", HR, "gizli-sifre-1", RoleName.IK);
        users.register("Ece", OTHER_HR, "gizli-sifre-1", RoleName.IK);
        hiring.createCompany("Örnek A.Ş.", HR);
        postingId = hiring.publish("Java Geliştirici", "Java Spring Docker Kubernetes", HR).getId();
        cvId = candidates.addCv("Java CV", "Java Spring", CANDIDATE).getId();
    }

    @AfterEach
    void cleanUp() {
        database.clean();
    }

    @Test
    void databaseHasAtLeast15Tables() {
        List<String> tables = jdbc.queryForList(
                "select lower(table_name) from information_schema.tables where table_schema = 'PUBLIC'", String.class);

        assertThat(tables).hasSizeGreaterThanOrEqualTo(15).contains("users", "roles", "user_roles", "companies",
                "job_postings", "skills", "posting_skills", "cvs", "applications", "application_events",
                "application_notes", "audit_logs", "analysis_record", "analysis_matched_keywords",
                "analysis_missing_keywords", "analysis_suggestions");
    }

    @Test
    void hrCreatesCompanyAndPublishesPosting() throws Exception {
        mockMvc.perform(get("/hr").with(hr(OTHER_HR)))
                .andExpect(content().string(containsString("id=\"company-form\"")));
        mockMvc.perform(post("/hr/company").param("name", "Deneme Ltd.").with(hr(OTHER_HR)))
                .andExpect(redirectedUrl("/hr")).andExpect(flash().attributeExists("message"));
        mockMvc.perform(post("/hr/postings").param("title", "Veri Mühendisi").param("description", "Python, SQL")
                .with(hr(OTHER_HR))).andExpect(flash().attributeExists("message"));

        mockMvc.perform(get("/postings").with(candidate()))
                .andExpect(content().string(containsString("Veri Mühendisi")))
                .andExpect(content().string(containsString("Deneme Ltd.")))
                .andExpect(content().string(containsString(">python<")));
        mockMvc.perform(get("/hr").with(hr(OTHER_HR)))
                .andExpect(content().string(containsString("Veri Mühendisi")))
                .andExpect(content().string(not(containsString("Java Geliştirici"))));
    }

    @Test
    void invalidPostingKeepsInputs() throws Exception {
        mockMvc.perform(post("/hr/postings").param("title", "Başlık").param("description", "...").with(hr(HR)))
                .andExpect(flash().attributeExists("error")).andExpect(flash().attribute("title", "Başlık"));
    }

    @Test
    void candidateManagesCvs() throws Exception {
        mockMvc.perform(post("/cvs").param("title", "İkinci CV").param("text", "Python").with(candidate()))
                .andExpect(flash().attributeExists("message"));
        mockMvc.perform(post("/cvs").param("title", "").param("text", "Python").with(candidate()))
                .andExpect(flash().attributeExists("error")).andExpect(flash().attribute("text", "Python"));
        mockMvc.perform(post("/cvs/" + cvId + "/delete").with(candidate()))
                .andExpect(flash().attributeExists("message"));

        mockMvc.perform(get("/cvs").with(candidate()))
                .andExpect(content().string(containsString("İkinci CV")))
                .andExpect(content().string(not(containsString("Java CV"))));
    }

    @Test
    void candidateAppliesOnceAndSeesStatusButNotNotes() throws Exception {
        apply().andExpect(redirectedUrl("/applications"));
        apply().andExpect(redirectedUrl("/postings/" + postingId)).andExpect(flash().attributeExists("error"));
        mockMvc.perform(post("/cvs/" + cvId + "/delete").with(candidate()))
                .andExpect(flash().attributeExists("error"));
        String base = "/hr/postings/" + postingId + "/applications/" + onlyApplication().getId();

        mockMvc.perform(post(base + "/status").param("status", "KABUL").with(hr(HR)))
                .andExpect(redirectedUrl("/hr/postings/" + postingId));
        mockMvc.perform(post(base + "/notes").param("text", "Gizli not").with(hr(HR)))
                .andExpect(flash().attributeExists("message"));

        mockMvc.perform(get("/hr/postings/" + postingId).with(hr(HR)))
                .andExpect(content().string(containsString("Gizli not")))
                .andExpect(content().string(containsString("Java Spring")))
                .andExpect(content().string(containsString("50%")));
        mockMvc.perform(get("/applications").with(candidate()))
                .andExpect(content().string(containsString("Kabul edildi")))
                .andExpect(content().string(not(containsString("Gizli not"))));
        mockMvc.perform(get("/postings/" + postingId).with(candidate()))
                .andExpect(content().string(containsString("id=\"already-applied\"")));
    }

    @Test
    void hrCannotReachApplicationsOfAnotherCompany() throws Exception {
        apply();
        long id = onlyApplication().getId();

        mockMvc.perform(get("/hr/postings/" + postingId).with(hr(OTHER_HR))).andExpect(status().isNotFound());
        mockMvc.perform(post("/hr/postings/" + postingId + "/applications/" + id + "/status").param("status", "RET")
                .with(hr(OTHER_HR))).andExpect(status().isNotFound());

        assertThat(onlyApplication().getStatus()).isEqualTo(ApplicationStatus.YENI);
    }

    @Test
    void closedPostingDisappears() throws Exception {
        mockMvc.perform(post("/hr/postings/" + postingId + "/close").with(hr(HR))).andExpect(redirectedUrl("/hr"));

        mockMvc.perform(get("/postings").with(candidate()))
                .andExpect(content().string(containsString("id=\"postings-empty\"")));
        mockMvc.perform(get("/postings/" + postingId).with(candidate())).andExpect(status().isNotFound());
        apply().andExpect(status().isNotFound());
    }

    @Test
    void adminSeesAuditLog() throws Exception {
        mockMvc.perform(get("/admin/logs").with(user("admin@example.com").roles("ADMIN")))
                .andExpect(content().string(containsString("İlan yayımladı: Java Geliştirici")))
                .andExpect(content().string(containsString(HR)));
    }

    @ParameterizedTest
    @CsvSource({"ADAY,/hr", "ADMIN,/hr", "IK,/cvs", "IK,/applications", "ADMIN,/cvs", "ADAY,/admin/logs",
            "IK,/admin/logs"})
    void rolesCannotOpenPagesOfOthers(String role, String path) throws Exception {
        mockMvc.perform(get(path).with(user("x@example.com").roles(role))).andExpect(status().isForbidden());
    }

    @Test
    void onlyCandidatesApply() throws Exception {
        mockMvc.perform(post("/postings/" + postingId + "/apply").param("cvId", "" + cvId).with(hr(HR)))
                .andExpect(status().isForbidden());

        assertThat(applications.count()).isZero();
    }

    private ResultActions apply() throws Exception {
        return mockMvc.perform(post("/postings/" + postingId + "/apply").param("cvId", "" + cvId).with(candidate()));
    }

    private JobApplication onlyApplication() {
        assertThat(applications.findAll()).hasSize(1);
        return applications.findAll().getFirst();
    }

    private static RequestPostProcessor candidate() {
        return user(CANDIDATE).roles("ADAY");
    }

    private static RequestPostProcessor hr(String email) {
        return user(email).roles("IK");
    }
}
