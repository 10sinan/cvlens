package com.cvlens.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import com.cvlens.support.FakeJobSite;

/** Uygulamanın kendi (değiştirilmemiş) ayarlarıyla yerel adreslere istek atılamadığını doğrular. */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser
class JobLinkDefaultSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void localAddressIsRejectedWithoutSendingRequest() throws Exception {
        try (FakeJobSite site = new FakeJobSite()) {
            String url = site.page("/ilan", "<p>Java</p>");

            mockMvc.perform(multipart("/analyze").param("cvText", "Java").param("jobUrl", url))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().string(containsString("iç ağ adreslerine erişilemez")));

            assertThat(site.requestCount()).isZero();
        }
    }
}
