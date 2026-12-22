package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.ResourcePropertySource;

/**
 * Uygulamanın gerçek Gemini ayarları. Diğer testler bu değerleri ezdiği için dosya doğrudan okunur.
 */
class GeminiSettingsTest {

    private static PropertySourcesPropertyResolver settings(Map<String, Object> environment) throws IOException {
        MutablePropertySources sources = new MutablePropertySources();
        sources.addLast(new MapPropertySource("ortam", environment));
        sources.addLast(new ResourcePropertySource(new FileSystemResource("src/main/resources/application.properties")));
        return new PropertySourcesPropertyResolver(sources);
    }

    @Test
    void keyComesFromEnvironmentAndRequestsGoToGoogle() throws IOException {
        PropertySourcesPropertyResolver settings = settings(Map.of("GEMINI_API_KEY", "abc"));

        assertThat(settings.getProperty("cvlens.gemini.api-key")).isEqualTo("abc");
        assertThat(settings.getProperty("cvlens.gemini.base-url"))
                .isEqualTo("https://generativelanguage.googleapis.com");
    }

    @Test
    void keyIsEmptyWhenEnvironmentHasNone() throws IOException {
        assertThat(settings(Map.of()).getProperty("cvlens.gemini.api-key")).isEmpty();
    }
}
