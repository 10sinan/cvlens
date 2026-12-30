package com.cvlens.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ScenarioPlanTest {

    private static final String VALID = """
            {"title":"Boş CV","requirementId":"G3","cvText":"","jobText":"Java","useAi":false,"expected":"ERROR"}""";

    private static String plan(String... scenarios) {
        return "{\"gaps\":[\"Uzun metin denenmemiş\"],\"scenarios\":[" + String.join(",", scenarios) + "]}";
    }

    @Test
    void readsScenariosAndGaps() {
        ScenarioPlan plan = ScenarioPlan.parse(plan(VALID, VALID, VALID));

        assertThat(plan.gaps()).containsExactly("Uzun metin denenmemiş");
        assertThat(plan.scenarios()).hasSize(3).first()
                .isEqualTo(new Scenario("Boş CV", "G3", "", "Java", false, Expectation.ERROR));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\"expected\":\"DELETE_ALL\"", "\"requirementId\":\"G99\"", "\"cvText\":5", "\"title\":\" \"", "\"useAi\":\"evet\""})
    void dropsScenarioWithInvalidField(String invalidField) {
        String name = invalidField.substring(0, invalidField.indexOf(':'));
        String invalid = VALID.replaceFirst(name + ":(\"[^\"]*\"|false)", invalidField);

        assertThat(invalid).isNotEqualTo(VALID);
        assertThat(ScenarioPlan.parse(plan(invalid, VALID, VALID, VALID)).scenarios()).hasSize(3);
    }

    @Test
    void dropsScenarioWithTooLongText() {
        String tooLong = VALID.replace("\"Java\"", "\"" + "a".repeat(ScenarioPlan.MAX_TEXT_CHARS + 1) + "\"");

        assertThat(ScenarioPlan.parse(plan(tooLong, VALID, VALID, VALID)).scenarios()).hasSize(3);
    }

    @Test
    void keepsAtMostTheAllowedNumberOfScenarios() {
        String[] many = Collections.nCopies(ScenarioPlan.MAX_SCENARIOS + 1, VALID).toArray(String[]::new);

        assertThat(ScenarioPlan.parse(plan(many)).scenarios()).hasSize(ScenarioPlan.MAX_SCENARIOS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "merhaba", "[]", "{}", "{\"scenarios\":[]}"})
    void rejectsUnusablePlan(String json) {
        assertThatThrownBy(() -> ScenarioPlan.parse(json)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsPlanWithTooFewValidScenarios() {
        assertThatThrownBy(() -> ScenarioPlan.parse(plan(VALID, VALID))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void committedBaselineCoversEveryExpectation() {
        assertThat(ScenarioPlan.baseline().scenarios()).extracting(Scenario::expected).contains(Expectation.values());
        assertThat(ScenarioPlan.baseline().scenarios()).extracting(Scenario::requirementId)
                .containsAll(ScenarioPlan.REQUIREMENT_IDS);
    }
}
