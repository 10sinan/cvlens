package com.cvlens.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import com.cvlens.repository.JobApplicationRepository;
import com.cvlens.repository.UserRepository;
import com.cvlens.support.DatabaseCleaner;

/** Yöneticinin "Demo verileri ekle" butonu (G16) gerçek veritabanı ve güvenlik zinciriyle. */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
class DemoDataIntegrationTest {

    private static final String ADMIN = "admin@cvlens.local";

    @Autowired
    private DatabaseCleaner database;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository users;

    @Autowired
    private JobApplicationRepository applications;

    @BeforeEach
    void cleanDatabase() {
        database.clean();
    }

    @ParameterizedTest
    @CsvSource({
            "/, aday@cvlens.local, ADAY, history-table",
            "/postings, aday@cvlens.local, ADAY, postings-table",
            "/cvs, aday@cvlens.local, ADAY, cvs-table",
            "/applications, aday@cvlens.local, ADAY, applications-table",
            "/hr, ik@cvlens.local, IK, hr-postings",
            "/, admin@cvlens.local, ADMIN, history-table",
            "/admin/logs, admin@cvlens.local, ADMIN, logs-table"})
    void demoDataFillsScreens(String path, String email, String role, String table) throws Exception {
        load();

        mockMvc.perform(get(path).with(user(email).roles(role))).andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"" + table + "\"")));
    }

    @Test
    void secondClickAddsNothing() throws Exception {
        load();
        long userCount = users.count();
        long applicationCount = applications.count();

        mockMvc.perform(post("/admin/demo-data").with(user(ADMIN).roles("ADMIN")))
                .andExpect(redirectedUrl("/admin/users")).andExpect(flash().attributeExists("error"));

        assertThat(users.count()).isEqualTo(userCount);
        assertThat(applications.count()).isEqualTo(applicationCount).isPositive();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADAY", "IK"})
    void onlyAdminLoadsDemoData(String role) throws Exception {
        mockMvc.perform(post("/admin/demo-data").with(user("x").roles(role))).andExpect(status().isForbidden());

        assertThat(users.count()).isZero();
    }

    private void load() throws Exception {
        mockMvc.perform(post("/admin/demo-data").with(user(ADMIN).roles("ADMIN")))
                .andExpect(redirectedUrl("/admin/users")).andExpect(flash().attributeExists("message"));
    }
}
