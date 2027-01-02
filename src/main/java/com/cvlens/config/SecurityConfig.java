package com.cvlens.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.unit.DataSize;

import jakarta.servlet.http.HttpServletRequest;

/** Hangi sayfayı kimin açabileceği. Listelenmeyen her adres giriş ister. */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            @Value("${spring.servlet.multipart.max-request-size}") DataSize maxRequestSize) throws Exception {
        return http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/health", "/login", "/register", "/css/**", "/error").permitAll()
                        .requestMatchers("/admin/**", "/h2-console/**").hasRole("ADMIN")
                        .requestMatchers("/hr/**").hasRole("IK")
                        .requestMatchers("/cvs/**", "/applications/**", "/postings/*/apply").hasRole("ADAY")
                        .anyRequest().authenticated())
                .formLogin(form -> form.loginPage("/login").defaultSuccessUrl("/", true))
                .logout(Customizer.withDefaults())
                // H2 konsolu kendi formlarında CSRF belirteci göndermez ve çerçeve (frame) kullanır.
                .csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**")
                        .ignoringRequestMatchers(request -> isTooLargeUpload(request, maxRequestSize)))
                .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin))
                .build();
    }

    /**
     * Tomcat bu istekleri zaten her zaman reddeder (413), yani işlem yapılamaz. CSRF denetimi atlanmazsa belirteç
     * aranırken gövde okunur ve hata, anlaşılır sayfayı gösteren {@code UploadLimitAdvice}'a ulaşmadan oluşur.
     */
    private static boolean isTooLargeUpload(HttpServletRequest request, DataSize maxRequestSize) {
        String type = request.getContentType();
        return type != null && type.startsWith(MediaType.MULTIPART_FORM_DATA_VALUE)
                && request.getContentLengthLong() > maxRequestSize.toBytes();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
