package com.cvlens.agent;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Çalıştırılacak senaryolar ve mevcut testlerde görülen eksikler. */
record ScenarioPlan(List<String> gaps, List<Scenario> scenarios) {

    static final int MIN_SCENARIOS = 3;
    static final int MAX_SCENARIOS = 8;
    static final int MAX_TEXT_CHARS = 5_000;

    /** Yalnızca metin alanlarıyla denenebilen gereksinimler; PDF ve link E2E testlerindedir. */
    static final List<String> REQUIREMENT_IDS = List.of("G1", "G2", "G3", "G4", "G10");

    static final Map<String, Object> SCHEMA = Map.of(
            "type", "object",
            "properties", Map.of(
                    "gaps", Map.of("type", "array", "items", Map.of("type", "string"), "maxItems", 5),
                    "scenarios", Map.of("type", "array", "minItems", MIN_SCENARIOS, "maxItems", MAX_SCENARIOS,
                            "items", Map.of(
                                    "type", "object",
                                    "properties", Map.of(
                                            "title", Map.of("type", "string"),
                                            "requirementId", Map.of("type", "string", "enum", REQUIREMENT_IDS),
                                            "cvText", Map.of("type", "string"),
                                            "jobText", Map.of("type", "string"),
                                            "useAi", Map.of("type", "boolean"),
                                            "expected", Map.of("type", "string", "enum",
                                                    Arrays.stream(Expectation.values()).map(Enum::name).toList())),
                                    "required", List.of("title", "requirementId", "cvText", "jobText", "useAi",
                                            "expected")))),
            "required", List.of("gaps", "scenarios"));

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /**
     * Kurallara uymayan senaryolar atlanır.
     *
     * @throws IllegalArgumentException yanıt okunamıyorsa veya yeterince geçerli senaryo yoksa
     */
    static ScenarioPlan parse(String json) {
        JsonNode root;
        try {
            root = JSON.readTree(json);
        } catch (JacksonException e) {
            throw new IllegalArgumentException("Senaryo planı JSON olarak okunamadı.");
        }
        List<Scenario> scenarios = new ArrayList<>();
        for (JsonNode node : root.path("scenarios")) {
            if (scenarios.size() < MAX_SCENARIOS && isValid(node)) {
                scenarios.add(new Scenario(node.path("title").asString().strip(),
                        node.path("requirementId").asString(), node.path("cvText").asString(),
                        node.path("jobText").asString(), node.path("useAi").asBoolean(),
                        Expectation.valueOf(node.path("expected").asString())));
            }
        }
        if (scenarios.size() < MIN_SCENARIOS) {
            throw new IllegalArgumentException("Planda yalnızca " + scenarios.size() + " geçerli senaryo var.");
        }
        return new ScenarioPlan(texts(root.path("gaps")), List.copyOf(scenarios));
    }

    /** Yapay zekâya ulaşılamadığında çalıştırılan, depoda duran senaryolar. */
    static ScenarioPlan baseline() {
        try (InputStream in = ScenarioPlan.class.getResourceAsStream("/agent/baseline-scenarios.json")) {
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static List<String> texts(JsonNode array) {
        List<String> texts = new ArrayList<>();
        for (JsonNode item : array) {
            if (item.isString() && !item.asString().isBlank()) {
                texts.add(item.asString().strip());
            }
        }
        return List.copyOf(texts);
    }

    private static boolean isValid(JsonNode node) {
        return node.path("title").isString() && !node.path("title").asString().isBlank()
                && node.path("requirementId").isString()
                && REQUIREMENT_IDS.contains(node.path("requirementId").asString())
                && isAcceptedText(node.path("cvText")) && isAcceptedText(node.path("jobText"))
                && node.path("useAi").isBoolean()
                && node.path("expected").isString()
                && Arrays.stream(Expectation.values()).anyMatch(e -> e.name().equals(node.path("expected").asString()));
    }

    private static boolean isAcceptedText(JsonNode text) {
        return text.isString() && text.asString().length() <= MAX_TEXT_CHARS;
    }
}
