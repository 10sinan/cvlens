package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.cvlens.model.ApplicationEvent;
import com.cvlens.model.ApplicationStatus;
import com.cvlens.model.Company;
import com.cvlens.model.Cv;
import com.cvlens.model.JobApplication;
import com.cvlens.model.JobPosting;
import com.cvlens.model.Role;
import com.cvlens.model.RoleName;
import com.cvlens.model.UserAccount;
import com.cvlens.repository.AnalysisRepository;
import com.cvlens.repository.CvRepository;
import com.cvlens.repository.JobApplicationRepository;
import com.cvlens.repository.JobPostingRepository;
import com.cvlens.repository.UserRepository;

class CandidateServiceTest {

    private static final String EMAIL = "ayse@example.com";

    private final CvRepository cvs = mock(CvRepository.class);
    private final JobPostingRepository postings = mock(JobPostingRepository.class);
    private final JobApplicationRepository applications = mock(JobApplicationRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AuditService audit = mock(AuditService.class);
    private final CandidateService service = new CandidateService(cvs, postings, applications, users,
            new ScoringService(mock(AnalysisRepository.class), new SkillCatalog()), audit);

    private final UserAccount candidate = new UserAccount(EMAIL, "Ayşe", "ozet", new Role(RoleName.ADAY));
    private final Cv cv = new Cv(candidate, "Java CV", "Java Spring");
    private final JobPosting posting = new JobPosting(
            new Company("Örnek A.Ş.", new UserAccount("ik@example.com", "Can", "ozet", new Role(RoleName.IK))),
            "Java Geliştirici", "Java Spring Docker Kubernetes");

    @BeforeEach
    void setUp() {
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(candidate));
        when(cvs.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(applications.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(cvs.findByIdAndOwnerEmail(3L, EMAIL)).thenReturn(Optional.of(cv));
        when(postings.findById(5L)).thenReturn(Optional.of(posting));
    }

    @Test
    void cvIsSavedForItsOwner() {
        Cv saved = service.addCv(" Java CV ", " Java Spring ", EMAIL);

        assertThat(saved.getTitle()).isEqualTo("Java CV");
        assertThat(saved.getText()).isEqualTo("Java Spring");
        assertThat(saved.getOwner()).isSameAs(candidate);
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "!!! ... ???"})
    void cvWithoutMeaningfulTextIsRejected(String text) {
        assertThatIllegalArgumentException().isThrownBy(() -> service.addCv("CV", text, EMAIL))
                .withMessageContaining("CV metni");
        verify(cvs, never()).save(any());
    }

    @Test
    void cvTitleHasAtMost150Characters() {
        assertThat(service.addCv("a".repeat(150), "Java", EMAIL).getTitle()).hasSize(150);
        assertThatIllegalArgumentException().isThrownBy(() -> service.addCv("a".repeat(151), "Java", EMAIL))
                .withMessage("CV adı boş olamaz ve en fazla 150 karakter olabilir.");
    }

    @Test
    void unknownUserCannotAddCv() {
        assertThatThrownBy(() -> service.addCv("CV", "Java", "yok@example.com")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void unusedCvIsDeletedButUsedOneIsKept() {
        service.deleteCv(3, EMAIL);
        verify(cvs).delete(cv);

        when(applications.existsByCvId(3L)).thenReturn(true);
        assertThatIllegalArgumentException().isThrownBy(() -> service.deleteCv(3, EMAIL))
                .withMessageContaining("silinemez");
        verify(cvs).delete(cv);
    }

    @Test
    void cvOfAnotherUserIsNotFound() {
        assertThatThrownBy(() -> service.deleteCv(3, "baska@example.com")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.apply(5, 3, "baska@example.com")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void applicationIsScoredAndStartsAsNew() {
        JobApplication application = service.apply(5, 3, EMAIL);

        assertThat(application.getMatchScore()).isEqualTo(50);
        assertThat(application.getPosting()).isSameAs(posting);
        assertThat(application.getCv()).isSameAs(cv);
        assertThat(application.getCandidate()).isSameAs(candidate);
        assertThat(application.getEvents()).extracting(ApplicationEvent::getStatus)
                .containsExactly(ApplicationStatus.YENI);
        verify(audit).log(EMAIL, "Başvurdu: Java Geliştirici");
    }

    @Test
    void secondApplicationToSamePostingIsRejected() {
        assertThat(service.hasApplied(5, EMAIL)).isFalse();
        when(applications.existsByPostingIdAndCandidateEmail(5L, EMAIL)).thenReturn(true);

        assertThat(service.hasApplied(5, EMAIL)).isTrue();
        assertThatIllegalArgumentException().isThrownBy(() -> service.apply(5, 3, EMAIL))
                .withMessageContaining("zaten");
        verify(applications, never()).save(any());
    }

    @Test
    void closedOrMissingPostingIsNotFound() {
        assertThat(service.findOpenPosting(5)).isSameAs(posting);
        posting.close();

        assertThatThrownBy(() -> service.apply(5, 3, EMAIL)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.findOpenPosting(6)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void listsComeFromRepositories() {
        List<JobApplication> own = List.of(new JobApplication(posting, cv, 50));
        when(cvs.findAllByOwnerEmailOrderByIdDesc(EMAIL)).thenReturn(List.of(cv));
        when(postings.findAllByOpenTrueOrderByIdDesc()).thenReturn(List.of(posting));
        when(applications.findAllByCandidateEmailOrderByIdDesc(EMAIL)).thenReturn(own);

        assertThat(service.findCvs(EMAIL)).containsExactly(cv);
        assertThat(service.findOpenPostings()).containsExactly(posting);
        assertThat(service.findApplications(EMAIL)).isEqualTo(own);
    }
}
