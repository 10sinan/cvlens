package com.cvlens.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProjectContextTest {

    @Test
    void readsFunctionalRequirementsFromDocument() {
        assertThat(ProjectContext.requirements().lines()).hasSize(10)
                .first().asString().startsWith("G1: ").contains("uyum yüzdesi");
    }

    @Test
    void listsExistingE2eTests() {
        assertThat(ProjectContext.e2eTestNames())
                .contains("AnalysisE2ETest.emptyCvShowsError", "PdfUploadE2ETest.invalidPdfShowsError");
    }
}
