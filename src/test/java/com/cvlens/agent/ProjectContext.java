package com.cvlens.agent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Ajana verilen proje bilgisi: belgedeki gereksinimler ve var olan E2E testleri. */
final class ProjectContext {

    private static final Pattern REQUIREMENT = Pattern.compile("(?m)^\\| \\*\\*(G\\d+)\\*\\* \\| (.+) \\|$");
    private static final Pattern TEST_METHOD = Pattern.compile("@Test\\s+void (\\w+)\\(");

    private ProjectContext() {
    }

    /** Her satırda bir fonksiyonel gereksinim: "G1: ...". */
    static String requirements() {
        return REQUIREMENT.matcher(read(Path.of("docs", "DOGRULAMA-GECERLEME.md"))).results()
                .map(match -> match.group(1) + ": " + match.group(2))
                .collect(Collectors.joining("\n"));
    }

    static List<String> e2eTestNames() {
        try (Stream<Path> files = Files.list(Path.of("src", "test", "java", "com", "cvlens", "e2e"))) {
            return files.filter(file -> file.toString().endsWith(".java")).sorted()
                    .flatMap(file -> TEST_METHOD.matcher(read(file)).results()
                            .map(match -> file.getFileName().toString().replace(".java", ".") + match.group(1)))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
