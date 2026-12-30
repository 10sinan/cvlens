package com.cvlens.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class InvariantsTest {

    private static final Scenario NORMAL = scenario("Java", "Java Docker", false);

    private static Scenario scenario(String cv, String job, boolean useAi) {
        return new Scenario("Deneme", "G1", cv, job, useAi, Expectation.RESULT);
    }

    private static Observation result(int score, List<String> matched, List<String> missing, long newRows) {
        return new Observation(null, null, score, matched, missing, false, false, newRows, "");
    }

    private static Observation error(long newRows) {
        return new Observation(null, "CV metni boş olamaz.", null, List.of(), List.of(), false, false, newRows, "");
    }

    @Test
    void consistentResultHasNoViolation() {
        assertThat(Invariants.violations(NORMAL, result(50, List.of("java"), List.of("docker"), 1))).isEmpty();
    }

    @Test
    void errorForBlankInputHasNoViolation() {
        assertThat(Invariants.violations(scenario(" ", "Java", false), error(0))).isEmpty();
    }

    @Test
    void crashedPageIsViolation() {
        assertThat(Invariants.violations(NORMAL, Observation.crashed("HTTP 500", 0, ""))).singleElement().asString()
                .contains("HTTP 500");
    }

    @ParameterizedTest
    @CsvSource({"'  ',Java", "Java,''", "!!! ... ???,Java", "Java,!!!"})
    void resultForMeaninglessInputIsViolation(String cv, String job) {
        assertThat(Invariants.violations(scenario(cv, job, false), result(0, List.of(), List.of("java"), 1)))
                .singleElement().asString().contains("anlamsız");
    }

    @Test
    void errorThatSavesARecordIsViolation() {
        assertThat(Invariants.violations(NORMAL, error(1))).singleElement().asString().contains("geçmiş");
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 2})
    void resultMustAddExactlyOneRecord(long newRows) {
        assertThat(Invariants.violations(NORMAL, result(50, List.of("java"), List.of("docker"), newRows)))
                .singleElement().asString().contains("geçmiş");
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 101})
    void scoreOutsideRangeIsViolation(int score) {
        assertThat(Invariants.violations(NORMAL, result(score, List.of("java"), List.of("docker"), 1)))
                .singleElement().asString().contains("0-100");
    }

    @Test
    void keywordInBothListsIsViolation() {
        assertThat(Invariants.violations(NORMAL, result(50, List.of("java"), List.of("java"), 1)))
                .singleElement().asString().contains("java");
    }

    @Test
    void scoreMustAgreeWithLists() {
        assertThat(Invariants.violations(NORMAL, result(90, List.of("java"), List.of(), 1))).hasSize(1);
        assertThat(Invariants.violations(NORMAL, result(10, List.of(), List.of("java"), 1))).hasSize(1);
    }

    @Test
    void neitherResultNorErrorIsViolation() {
        Observation nothing = new Observation(null, null, null, List.of(), List.of(), false, false, 0, "");
        assertThat(Invariants.violations(NORMAL, nothing)).hasSize(1);
    }

    @Test
    void missingAiNoticeIsViolationWhenAiWasRequested() {
        assertThat(Invariants.violations(scenario("Java", "Java Docker", true),
                result(50, List.of("java"), List.of("docker"), 1))).singleElement().asString().contains("yapay zekâ");
    }

    @ParameterizedTest
    @CsvSource({"RESULT,true", "ERROR,false", "GENERAL_NOTE,false"})
    void comparesExpectationWithObservation(Expectation expected, boolean met) {
        assertThat(expected.isMetBy(result(50, List.of("java"), List.of("docker"), 1))).isEqualTo(met);
    }
}
