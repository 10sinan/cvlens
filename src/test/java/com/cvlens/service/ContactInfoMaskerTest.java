package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ContactInfoMaskerTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            ayse.yilmaz+is@posta.example.com yazın   | [e-posta] yazın
            Çağrı: çağrı@örnek.com                   | Çağrı: [e-posta]
            https://ornek.com/ayse?x=1 sitem         | [link] sitem
            www.ornek.com sitem                      | [link] sitem
            linkedin.com/in/ayse                     | [link]
            tr.linkedin.com/in/ayse                  | [link]
            GitHub.com/ayse                          | [link]
            Tel: +90 532 123 45 67                   | Tel: [telefon]
            Tel: +90 (532) 123 45 67                 | Tel: [telefon]
            Tel: +49 151 23456789                    | Tel: [telefon]
            Tel: 0532 123 45 67                      | Tel: [telefon]
            Tel: 05321234567                         | Tel: [telefon]
            Tel: 0(532) 123 45 67                    | Tel: [telefon]
            Tel: (0532) 123 45 67                    | Tel: [telefon]
            Tel: 0212-123-45-67                      | Tel: [telefon]
            Tel: 532 123 4567                        | Tel: [telefon]
            Tel: 905321234567                        | Tel: [telefon]
            Tel: 0532/123 45 67                      | Tel: [telefon]
            Tel: 0532 - 123 - 45 - 67                | Tel: [telefon]
            Tel: 0532–123–45–67                      | Tel: [telefon]
            Tel: +90 532–123–45–67                   | Tel: [telefon]
            Tel: +90.532.123.45.67                   | Tel: [telefon]
            Tel: 0532 12 34 567                      | Tel: [telefon]
            Tel: 0532 123 45  67                     | Tel: [telefon]
            Tel: 0850 123 45 67                      | Tel: [telefon]
            C++ +90 532 123 45 67                    | C++ [telefon]
            gitlab.com/ayse medium.com/@ayse         | [link] [link]
            instagram.com/ayse bitbucket.org/ayse    | [link] [link]
            ayse.github.io                           | [link]
            TC: 12345678901                          | TC: [kimlik no]
            """)
    void contactInfoIsMasked(String text, String expected) {
        assertThat(ContactInfoMasker.mask(text)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Java 21, Spring Boot 4.2.1, C++ ve C#",
            "01.2019 - 05.2023 arası Acme",
            "2019-2023, 2015 - 2019",
            "15.06.2019 - 20.08.2023",
            "02/2019 – 05/2023",
            "C++17 2019 - 2023, C++20 01.2021 - 05.2023",
            "+10.000.000 indirme",
            "Node.js/Express, ASP.NET/C#",
            "10+ yıl deneyim, 1.500.000 kullanıcı, %99,95",
            "GitHub Actions, @Transactional, github.com"
    })
    void experienceDetailsAreKept(String text) {
        assertThat(ContactInfoMasker.mask(text)).isEqualTo(text);
    }

    @Test
    void phoneDoesNotSwallowTheNextLine() {
        assertThat(ContactInfoMasker.mask("+90 532 123 45 67\n2019 Java")).isEqualTo("[telefon]\n2019 Java");
    }

    @Test
    void addressWithThousandsOfLabelsDoesNotOverflowTheStack() {
        assertThat(ContactInfoMasker.mask("Java a@a" + ".a".repeat(100_000))).isEqualTo("Java [e-posta]");
    }

    @Test
    void hugeTextWithoutSeparatorsIsMaskedQuickly() {
        String letters = "a".repeat(300_000);
        String digits = "1".repeat(300_000);

        Assertions.assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            assertThat(ContactInfoMasker.mask(letters)).isEqualTo(letters);
            assertThat(ContactInfoMasker.mask(digits)).isEqualTo(digits);
        });
    }
}
