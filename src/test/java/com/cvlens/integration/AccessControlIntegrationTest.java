package com.cvlens.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import com.cvlens.config.DemoAccounts;
import com.cvlens.model.RoleName;
import com.cvlens.model.UserAccount;
import com.cvlens.repository.AnalysisRepository;
import com.cvlens.repository.UserRepository;
import com.cvlens.service.UserService;
import com.cvlens.support.DatabaseCleaner;

/** Giriş, kayıt ve rol yetkileri (G11, G12) gerçek güvenlik zinciriyle. */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
class AccessControlIntegrationTest {

    private static final String PASSWORD = "gizli-sifre-1";

    @Autowired
    private DatabaseCleaner database;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository users;

    @Autowired
    private AnalysisRepository analyses;

    @BeforeEach
    void cleanDatabase() {
        database.clean();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/admin/users", "/admin/logs", "/h2-console/", "/postings", "/cvs", "/applications", "/hr"})
    void anonymousVisitorIsSentToLogin(String path) throws Exception {
        mockMvc.perform(get(path)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADAY", "IK"})
    void onlyAdminOpensUserManagement(String role) throws Exception {
        UserAccount target = userService.register("Hedef", "hedef@example.com", PASSWORD, RoleName.ADAY);

        mockMvc.perform(get("/admin/users").with(user("x").roles(role))).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/users/" + target.getId() + "/role").param("role", "ADMIN")
                .with(user("x").roles(role))).andExpect(status().isForbidden());

        assertThat(users.findByEmail("hedef@example.com").orElseThrow().getRole()).isEqualTo(RoleName.ADAY);
    }

    @Test
    void registeredUserLogsInAsCandidate() throws Exception {
        mockMvc.perform(post("/register").param("fullName", "Ayşe").param("email", "Ayse@Example.com")
                        .param("password", PASSWORD).param("role", "ADMIN"))
                .andExpect(redirectedUrl("/login?registered"));

        mockMvc.perform(formLogin().user("ayse@example.com").password(PASSWORD))
                .andExpect(authenticated().withUsername("ayse@example.com").withRoles("ADAY"));
        mockMvc.perform(formLogin().user("ayse@example.com").password("yanlis-sifre"))
                .andExpect(unauthenticated());
    }

    @Test
    void invalidRegistrationShowsErrorAndKeepsInputsExceptPassword() throws Exception {
        mockMvc.perform(post("/register").param("fullName", "Ayşe").param("email", "ayse@example.com")
                        .param("password", "kisa"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("id=\"register-error\"")))
                .andExpect(content().string(containsString("ayse@example.com")))
                .andExpect(content().string(not(containsString("kisa"))));

        assertThat(users.count()).isZero();
    }

    @Test
    void adminChangesRoleOfOthersButNotOwn() throws Exception {
        UserAccount admin = userService.register("Yönetici", "admin@example.com", PASSWORD, RoleName.ADMIN);
        UserAccount target = userService.register("Hedef", "hedef@example.com", PASSWORD, RoleName.ADAY);

        mockMvc.perform(post("/admin/users/" + target.getId() + "/role").param("role", "IK")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(redirectedUrl("/admin/users")).andExpect(flash().attributeExists("message"));
        mockMvc.perform(post("/admin/users/" + admin.getId() + "/role").param("role", "ADAY")
                        .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(flash().attributeExists("error"));

        assertThat(users.findByEmail("hedef@example.com").orElseThrow().getRole()).isEqualTo(RoleName.IK);
        assertThat(users.findByEmail("admin@example.com").orElseThrow().getRole()).isEqualTo(RoleName.ADMIN);
    }

    @Test
    void historyIsVisibleOnlyToItsOwner() throws Exception {
        mockMvc.perform(post("/analyze").param("cvText", "Java").param("jobDescriptionText", "Java Docker")
                .with(user("ayse@example.com"))).andExpect(status().isOk());

        mockMvc.perform(get("/").with(user("ayse@example.com")))
                .andExpect(content().string(containsString("id=\"history-table\"")));
        mockMvc.perform(get("/").with(user("baska@example.com")))
                .andExpect(content().string(containsString("id=\"history-empty\"")));
    }

    @Test
    void requestWithInvalidCsrfTokenIsRejected() throws Exception {
        mockMvc.perform(post("/analyze").param("cvText", "Java").param("jobDescriptionText", "Java Docker")
                        .with(user("ayse@example.com")).with(csrf().useInvalidToken()))
                .andExpect(status().isForbidden());

        assertThat(analyses.count()).isZero();
    }

    @Test
    void demoAccountsNeedPassword() {
        new DemoAccounts(userService, "").run(null);
        assertThat(users.count()).isZero();

        new DemoAccounts(userService, PASSWORD).run(null);
        assertThat(userService.findAll()).extracting(UserAccount::getRole)
                .containsExactly(RoleName.ADAY, RoleName.ADMIN, RoleName.IK);
    }
}
