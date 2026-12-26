package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class SkillCatalogTest {

    private final SkillCatalog catalog = new SkillCatalog();

    @Test
    void ordinaryWordsAreNotSkills() {
        assertThat(catalog.requiredBy("Dinamik ekibimize Java ve Docker bilen, takım çalışmasına yatkın, "
                + "iletişimi güçlü yazılım geliştirici arıyoruz.")).containsExactly("java", "docker");
    }

    @Test
    void skillsAreUniqueAndKeepTextOrder() {
        assertThat(catalog.requiredBy("Kafka, Java, kafka, JAVA, Redis")).containsExactly("kafka", "java", "redis");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            Postgres                 | postgresql
            k8s                      | kubernetes
            NodeJS                   | node.js
            Node.js                  | node.js
            mikroservis mimarisi     | microservices
            Golang                   | go
            RESTful                  | rest
            rest api                 | rest
            CI/CD                    | ci/cd
            C#                       | c#
            C++11                    | c++
            Java17                   | java
            Java17+                  | java
            Python3                  | python
            HTML5                    | html
            S3                       | s3
            ES6+ bilgisi              | javascript
            #java                    | java
            Docker'ı                 | docker
            Docker’a                 | docker
            Dockerize edilmiş        | docker
            Dockerized services      | docker
            .NET                     | .net
            .NET'te                  | .net
            .NET8                    | .net
            ASP.NET Core             | asp.net
            LİNUX                    | linux
            makine öğrenmesi         | machine learning
            MAKİNE ÖĞRENMESİ         | machine learning
            TASARIM KALIPLARI        | design patterns
            6 mikroservise ayırdım   | microservices
            mikro servislerin        | microservices
            birim testlerini yazmak  | unit testing
            entegrasyon testlerinin  | integration testing
            veri ambarını            | data warehouse
            yapay zekâyla            | artificial intelligence
            REST servislerini        | rest
            SOLID                    | solid principles
            SOLID prensiplerine      | solid principles
            PLSQL                    | pl/sql
            TSQL                     | t-sql
            SQLServer                | sql server
            .NetCore                 | .net
            ASP.NetCore              | asp.net
            EntityFramework          | entity framework
            SpringSecurity           | spring security
            Amazon Web Service       | aws
            Java Script              | javascript
            No-SQL                   | nosql
            GitLab CI                | gitlab ci/cd
            REST Assured             | rest assured
            test otomasyonunda       | test automation
            veri modellemesi         | data modeling
            nesne yönelimli programlamaya | oop
            sürekli entegrasyonu     | ci/cd
            sızma testleri           | penetration testing
            büyük veride             | big data
            We use React to build UI | react
            services in Go for banks | go
            from Go to Rust          | go;rust
            """)
    void spellingVariantsMapToOneSkill(String text, String skill) {
        assertThat(catalog.requiredBy(text)).containsExactly(skill.split(";"));
        assertThat(catalog.foundIn(text)).contains(skill.split(";"));
    }

    @Test
    void slashSeparatedSkillsAreAllFound() {
        assertThat(catalog.requiredBy("C#/.NET, HTML/CSS")).containsExactly("c#", ".net", "html", "css");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Spring Boot", "spring-boot", "Spring\nBoot", "Spring\u00a0Boot", "SpringBoot", "Spring Boot'u"})
    void multiWordSkillIsOneSkill(String text) {
        assertThat(catalog.requiredBy(text)).containsExactly("spring boot");
    }

    @Test
    void commaSeparatesSkills() {
        assertThat(catalog.requiredBy("SQL, Server yönetimi")).containsExactly("sql");
    }

    @Test
    void broaderSkillInsideLongerNameCountsOnlyForTheCandidate() {
        assertThat(catalog.requiredBy("Spring Boot")).containsExactly("spring boot");
        assertThat(catalog.foundIn("Spring Boot")).containsExactlyInAnyOrder("spring boot", "spring", "java");
        assertThat(catalog.foundIn("Spring")).containsExactly("spring", "java");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ready to go live with the rest", "Go beyond expectations", "Go to market", "Rest of the team",
            "You excel under pressure", "Excel in a fast-paced team", "swift answers", "React to change",
            "net maaş", "Net maaş", "ik@oracle.com", "İletişim: java@site.net", "www.oracle.com/java", "https://spring.io/docker",
            "site.net", "123 ++ ## 2026", "our customer's needs", "es", "ec",
            "Rest days and flexible hours", "Rest assured, we care", "solid experience", "Solid understanding",
            "Elastic, scalable infrastructure", "Elastic IP", "worker node", "Go live", "büyük veritabanları",
            "spark innovation, take the helm, a sense of unity"
    })
    void ordinaryUsesAreNotRequiredSkills(String jobText) {
        assertThat(catalog.requiredBy(jobText)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            SpringBoot      | spring boot;spring;java
            MSSQL           | sql server;sql
            NodeJS          | node.js;javascript
            Spring Data JPA | spring data jpa;spring;jpa;java
            ASP.NET Core    | asp.net;.net
            GitLab CI       | gitlab ci/cd;gitlab;ci/cd;git
            Java Script     | javascript
            No-SQL          | nosql
            """)
    void candidateHasSkillsContainedInTheNameOfTheirSkill(String cvText, String skills) {
        assertThat(catalog.foundIn(cvText)).containsExactlyInAnyOrder(skills.split(";"));
    }

    @Test
    void impliedSkillCountsOnlyForTheCandidate() {
        SkillCatalog custom = new SkillCatalog(List.of("sql", "postgresql | postgres => sql"));

        assertThat(custom.foundIn("Postgres")).containsExactly("postgresql", "sql");
        assertThat(custom.foundIn("SQL")).containsExactly("sql");
        assertThat(custom.requiredBy("Postgres")).containsExactly("postgresql");
    }

    @Test
    void impliedSkillsAreChained() {
        // Hedefler listede sonra gelebilir; "foo bar" adındaki "foo" da zincire katılır.
        SkillCatalog custom = new SkillCatalog(List.of("foo bar", "foo => baz, qux", "baz => end", "qux", "end"));

        assertThat(custom.foundIn("foo bar")).containsExactlyInAnyOrder("foo bar", "foo", "baz", "qux", "end");
        assertThat(custom.foundIn("baz")).containsExactlyInAnyOrder("baz", "end");
    }

    @Test
    void circularImplicationsEnd() {
        SkillCatalog custom = new SkillCatalog(List.of("foo => bar", "bar => baz", "baz => foo"));

        assertTimeoutPreemptively(Duration.ofSeconds(5),
                () -> assertThat(custom.foundIn("bar")).containsExactlyInAnyOrder("foo", "bar", "baz"));
    }

    @Test
    void ignoredPhraseInsideASkillNameIsNotASkill() {
        SkillCatalog custom = new SkillCatalog(List.of("foo bar baz", "! bar baz"));

        assertThat(custom.foundIn("foo bar baz")).containsExactly("foo bar baz");
    }

    @ParameterizedTest
    @ValueSource(strings = {"foo => missing", "foo =>", "foo => bar,", "foo => bar => bar", "foo => b"})
    void implicationMustPointToAListedSkill(String line) {
        // "b", bar becerisinin başka yazımıdır; hedef olarak görünen ad yazılmalı.
        assertThatThrownBy(() -> new SkillCatalog(List.of("bar | b", line)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining(line);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            PostgreSQL     | postgresql;sql
            MySQL          | mysql;sql
            Hibernate      | hibernate;jpa;java
            Next.js        | next.js;react;javascript
            pytest         | pytest;python;unit testing
            JUnit 5        | junit;unit testing
            Selenium       | selenium;test automation
            GitHub Actions | github actions;github;git;ci/cd
            EKS            | eks;kubernetes;aws
            Scrum          | scrum;agile
            Kubernetes     | kubernetes
            Redux          | redux
            C#             | c#
            """)
    void shippedImplications(String cvText, String skills) {
        assertThat(catalog.foundIn(cvText)).containsExactlyInAnyOrder(skills.split(";"));
    }

    @Test
    void listItemsAreSeparateSkills() {
        assertThat(catalog.requiredBy("- SQL\n- Server yönetimi\n  - React\r\n  - Native")).containsExactly("sql", "react");
        assertThat(catalog.requiredBy("Spring" + " ".repeat(20) + "Boot")).containsExactly("spring boot");
        assertThat(catalog.requiredBy("Spring" + " ".repeat(21) + "Boot")).containsExactly("spring");
    }

    @Test
    void elasticServicesOfAwsAreNotElasticsearch() {
        assertThat(catalog.requiredBy("AWS Elastic Beanstalk, Elasticsearch")).containsExactly("aws", "elasticsearch");
    }

    @Test
    void textWithSeparateAccentsIsRecognized() {
        String decomposed = Normalizer.normalize("MAKİNE ÖĞRENMESİ", Normalizer.Form.NFD);

        assertThat(catalog.requiredBy(decomposed)).containsExactly("machine learning");
    }

    @Test
    void ambiguousNamesCountInPostingWhenCapitalized() {
        assertThat(catalog.requiredBy("Go, REST ve Excel")).containsExactly("go", "rest", "excel");
    }

    @Test
    void ambiguousNamesCountInLowercaseCv() {
        assertThat(catalog.foundIn("java, go, rest")).containsExactly("java", "go", "rest");
        assertThat(catalog.foundIn("the rest of the team")).isEmpty();
        assertThat(catalog.foundIn("Solid experience in Java. Rest of the time: Docker")).containsExactly("java", "docker");
        assertThat(catalog.foundIn("Reporting with Excel at a bank")).containsExactly("excel");
    }

    @Test
    void addressIsRemovedWithoutItsNeighbours() {
        assertThat(catalog.requiredBy("ik@oracle.com,Java;https://spring.io,Docker (www.redis.io) Kafka, x@redis.io\u00a0Git"))
                .containsExactly("java", "docker", "kafka", "git");
    }

    @Test
    void emptyTextHasNoSkills() {
        assertThat(catalog.requiredBy("")).isEmpty();
        assertThat(catalog.foundIn("")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "1", "+", ".", "a@", "java ", "spring-", "\u0316\u0301"})
    void hugeTextIsReadQuickly(String unit) {
        String text = "a" + unit.repeat(400_000 / unit.length());
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            catalog.requiredBy(text);
            catalog.foundIn(text);
        });
    }

    @Test
    void listFormatSupportsCommentsAliasesAndIgnoredPhrases() {
        SkillCatalog custom = new SkillCatalog(List.of("# java", "", "  ", "foo bar | fb", "?bar", "! bar none | foo off", "foo", "??baz"));

        assertThat(custom.requiredBy("java FB")).containsExactly("foo bar");
        assertThat(custom.requiredBy("bar, Bar, foo")).containsExactly("bar", "foo");
        assertThat(custom.requiredBy("baz, Baz")).isEmpty();
        assertThat(custom.requiredBy("BAZ")).containsExactly("baz");
        assertThat(custom.foundIn("baz")).containsExactly("baz");
        assertThat(custom.requiredBy("Bar none, Foo off")).isEmpty();
        assertThat(custom.foundIn("bar none foo")).containsExactly("foo");
    }

    @Test
    void starAcceptsSuffixesOnlyOnMarkedWords() {
        SkillCatalog custom = new SkillCatalog(List.of("foo | mavi kap*", "bar | kapak", "baz"));

        assertThat(custom.requiredBy("mavi kapları, mavi kap")).containsExactly("foo");
        assertThat(custom.requiredBy("kapak")).containsExactly("bar");
        assertThat(custom.requiredBy("bazlar, kapaklar, mavi ka")).isEmpty();
    }

    @Test
    void sameNameInTwoSkillsIsRejected() {
        assertThatThrownBy(() -> new SkillCatalog(List.of("foo | baz", "bar | BAZ")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("baz");
    }

    @Test
    void emptyNameIsRejected() {
        assertThatThrownBy(() -> new SkillCatalog(List.of("foo | ")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("foo");
    }

    /** Dosyadaki her yazım kendi becerisini bulmalı; ad virgül içerirse kayıtta ikiye bölünürdü. */
    @ParameterizedTest
    @MethodSource("shippedSkills")
    void everyShippedSpellingFindsItsOwnSkill(String line) {
        List<String> names = Arrays.stream(line.split("=>")[0].split("\\|")).map(name -> name.strip().replaceAll("^\\?+|\\*$", "")).toList();
        String skill = names.getFirst();

        assertThat(skill).doesNotContain(",").isLowerCase();
        for (String name : names) {
            assertThat(catalog.requiredBy(name.toUpperCase(Locale.ROOT))).as(name).containsExactly(skill);
            assertThat(catalog.foundIn(name)).as(name).contains(skill).doesNotContainNull();
        }
    }

    static Stream<String> shippedSkills() throws IOException {
        try (InputStream in = SkillCatalogTest.class.getResourceAsStream("/skills.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#") && !line.startsWith("!"))
                    .toList().stream();
        }
    }
}
