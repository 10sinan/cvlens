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
import org.springframework.test.util.ReflectionTestUtils;

import com.cvlens.model.ApplicationEvent;
import com.cvlens.model.ApplicationNote;
import com.cvlens.model.ApplicationStatus;
import com.cvlens.model.Company;
import com.cvlens.model.Cv;
import com.cvlens.model.JobApplication;
import com.cvlens.model.JobPosting;
import com.cvlens.model.PostingSkill;
import com.cvlens.model.Role;
import com.cvlens.model.RoleName;
import com.cvlens.model.Skill;
import com.cvlens.model.UserAccount;
import com.cvlens.repository.AnalysisRepository;
import com.cvlens.repository.CompanyRepository;
import com.cvlens.repository.JobApplicationRepository;
import com.cvlens.repository.JobPostingRepository;
import com.cvlens.repository.SkillRepository;
import com.cvlens.repository.UserRepository;

class HiringServiceTest {

    private static final String HR = "ik@example.com";

    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final JobPostingRepository postings = mock(JobPostingRepository.class);
    private final JobApplicationRepository applications = mock(JobApplicationRepository.class);
    private final SkillRepository skills = mock(SkillRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AuditService audit = mock(AuditService.class);
    private final SkillCatalog catalog = new SkillCatalog();
    private final HiringService service = new HiringService(companies, postings, applications, skills, users, catalog,
            new ScoringService(mock(AnalysisRepository.class), catalog), audit);

    private final UserAccount owner = new UserAccount(HR, "Can", "ozet", new Role(RoleName.IK));
    private final Company company = new Company("Örnek A.Ş.", owner);
    private final JobPosting posting = new JobPosting(company, "Java Geliştirici", "Java");
    private final JobApplication application = new JobApplication(posting,
            new Cv(new UserAccount("ayse@example.com", "Ayşe", "ozet", new Role(RoleName.ADAY)), "CV", "Java"), 100);

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(posting, "id", 5L);
        when(companies.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(postings.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(skills.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(users.findByEmail(HR)).thenReturn(Optional.of(owner));
        when(postings.findByIdAndCompanyOwnerEmail(5L, HR)).thenReturn(Optional.of(posting));
        when(applications.findByIdAndPostingCompanyOwnerEmail(9L, HR)).thenReturn(Optional.of(application));
    }

    @Test
    void eachHrUserHasOneCompany() {
        Company created = service.createCompany(" Örnek A.Ş. ", HR);

        assertThat(created.getName()).isEqualTo("Örnek A.Ş.");
        assertThat(created.getOwner()).isSameAs(owner);
        verify(audit).log(HR, "Şirket oluşturdu: Örnek A.Ş.");

        when(companies.findByOwnerEmail(HR)).thenReturn(Optional.of(created));
        assertThat(service.findCompany(HR)).containsSame(created);
        assertThatIllegalArgumentException().isThrownBy(() -> service.createCompany("İkinci", HR))
                .withMessageContaining("Zaten");
    }

    @Test
    void unknownUserCannotCreateCompany() {
        assertThatThrownBy(() -> service.createCompany("Örnek", "yok@example.com"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void publishedPostingStoresRequiredAndPreferredSkills() {
        when(companies.findByOwnerEmail(HR)).thenReturn(Optional.of(company));
        Skill java = new Skill("java");
        when(skills.findByName("java")).thenReturn(Optional.of(java));

        JobPosting published = service.publish("Java Geliştirici",
                "Java, Docker\n\nTercih sebebi:\nKafka, Docker", HR);

        assertThat(published.getSkills()).filteredOn(PostingSkill::isRequired)
                .extracting(s -> s.getSkill().getName()).containsExactlyInAnyOrder("java", "docker");
        assertThat(published.getSkills()).filteredOn(s -> !s.isRequired())
                .extracting(s -> s.getSkill().getName()).containsExactly("kafka");
        assertThat(published.getSkills()).extracting(PostingSkill::getSkill).contains(java);
        assertThat(published.isOpen()).isTrue();
        assertThat(published.getCompany()).isSameAs(company);
        verify(audit).log(HR, "İlan yayımladı: Java Geliştirici");
    }

    @Test
    void publishingNeedsCompany() {
        assertThatIllegalArgumentException().isThrownBy(() -> service.publish("Başlık", "Java", HR))
                .withMessageContaining("Önce şirketinizi");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {" ", "... !!!"})
    void postingWithoutMeaningfulTextIsRejected(String description) {
        when(companies.findByOwnerEmail(HR)).thenReturn(Optional.of(company));

        assertThatIllegalArgumentException().isThrownBy(() -> service.publish("Başlık", description, HR))
                .withMessageContaining("İlan metni");
        verify(postings, never()).save(any());
    }

    @Test
    void closedPostingIsLogged() {
        service.close(5, HR);

        assertThat(posting.isOpen()).isFalse();
        verify(audit).log(HR, "İlanı kapattı: Java Geliştirici");
    }

    @Test
    void postingAndApplicationsOfAnotherCompanyAreNotFound() {
        String other = "baska@example.com";

        assertThatThrownBy(() -> service.findPosting(5, other)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.close(5, other)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.findApplications(5, other)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.changeStatus(9, ApplicationStatus.KABUL, other))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.addNote(9, "not", other)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void statusChangeIsAddedToHistoryOnce() {
        JobApplication changed = service.changeStatus(9, ApplicationStatus.INCELENIYOR, HR);

        assertThat(changed.getStatus()).isEqualTo(ApplicationStatus.INCELENIYOR);
        assertThat(changed.getEvents()).extracting(ApplicationEvent::getStatus)
                .containsExactly(ApplicationStatus.YENI, ApplicationStatus.INCELENIYOR);
        verify(audit).log(HR, "Başvuru durumu: ayse@example.com → İnceleniyor");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.changeStatus(9, ApplicationStatus.INCELENIYOR, HR))
                .withMessageContaining("zaten");
        assertThat(changed.getEvents()).hasSize(2);
    }

    @Test
    void noteIsAdded() {
        assertThat(service.addNote(9, " Ara ", HR).getNotes()).extracting(ApplicationNote::getText)
                .containsExactly("Ara");
        assertThatIllegalArgumentException().isThrownBy(() -> service.addNote(9, " ", HR));
    }

    @Test
    void listsComeFromRepositories() {
        when(postings.findAllByCompanyOwnerEmailOrderByIdDesc(HR)).thenReturn(List.of(posting));
        when(applications.findAllByPostingIdOrderByMatchScoreDescIdAsc(5L)).thenReturn(List.of(application));

        assertThat(service.findPostings(HR)).containsExactly(posting);
        assertThat(service.findApplications(5, HR)).containsExactly(application);
    }
}
