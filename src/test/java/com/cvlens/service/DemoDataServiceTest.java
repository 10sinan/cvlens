package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import com.cvlens.model.ApplicationStatus;
import com.cvlens.model.Company;
import com.cvlens.model.Cv;
import com.cvlens.model.JobApplication;
import com.cvlens.model.JobPosting;
import com.cvlens.model.Role;
import com.cvlens.model.RoleName;
import com.cvlens.model.UserAccount;
import com.cvlens.repository.UserRepository;

class DemoDataServiceTest {

    private static final String ADMIN = "admin@example.com";

    private final UserRepository users = mock(UserRepository.class);
    private final UserService userService = mock(UserService.class);
    private final HiringService hiring = mock(HiringService.class);
    private final CandidateService candidates = mock(CandidateService.class);
    private final ScoringService scoring = mock(ScoringService.class);
    private final DemoDataService service = new DemoDataService(users, userService, hiring, candidates, scoring);

    private final Set<String> registered = new HashSet<>();
    private final List<String> historyOwners = new ArrayList<>();
    private final AtomicLong ids = new AtomicLong();

    @BeforeEach
    void setUp() {
        when(users.findByEmail(anyString())).thenAnswer(inv -> registered.contains(inv.<String>getArgument(0))
                ? Optional.of(user(inv.getArgument(0))) : Optional.empty());
        when(userService.register(any(), any(), any(), any())).thenAnswer(inv -> {
            registered.add(inv.getArgument(1));
            return user(inv.getArgument(1));
        });
        when(hiring.findCompany(any())).thenReturn(Optional.empty());
        when(hiring.publish(any(), any(), any())).thenAnswer(inv -> withId(
                new JobPosting(new Company("Şirket", user(inv.getArgument(2))), inv.getArgument(0), inv.getArgument(1))));
        when(candidates.addCv(any(), any(), any())).thenAnswer(inv -> withId(
                new Cv(user(inv.getArgument(2)), inv.getArgument(0), inv.getArgument(1))));
        when(candidates.apply(anyLong(), anyLong(), any())).thenAnswer(inv -> withId(
                new JobApplication(null, new Cv(user(inv.getArgument(2)), "CV", "Java"), 50)));
        when(scoring.analyzeAndSave(any(), any())).thenAnswer(inv -> {
            historyOwners.add(SecurityContextHolder.getContext().getAuthentication().getName());
            return null;
        });
        SecurityContextHolder.getContext().setAuthentication(login(ADMIN));
    }

    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void accountsAreCreatedWithTheirRoles() {
        service.load(ADMIN);

        ArgumentCaptor<String> emails = ArgumentCaptor.forClass(String.class);
        verify(userService, times(2)).register(any(), emails.capture(), any(), eq(RoleName.IK));
        assertThat(emails.getAllValues()).containsExactlyInAnyOrder(DemoDataService.HR, "mert@demo.example");
        emails = ArgumentCaptor.forClass(String.class);
        verify(userService, times(4)).register(any(), emails.capture(), any(), eq(RoleName.ADAY));
        assertThat(emails.getAllValues()).containsExactlyInAnyOrder(DemoDataService.CANDIDATE,
                "elif@demo.example", "burak@demo.example", "zeynep@demo.example");
    }

    /** Her aday kendi CV'siyle, yayımlanmış bir ilana başvurur; durumu o ilanın sahibi değiştirir. */
    @Test
    void recordsAreLinkedToEachOther() {
        Map<Long, String> postingOwners = new HashMap<>();
        Map<Long, String> cvOwners = new HashMap<>();
        Map<Long, String> applicationOwners = new HashMap<>();
        when(hiring.publish(any(), any(), any())).thenAnswer(inv -> {
            JobPosting posting = withId(new JobPosting(null, inv.getArgument(0), inv.getArgument(1)));
            postingOwners.put(posting.getId(), inv.getArgument(2));
            return posting;
        });
        when(candidates.addCv(any(), any(), any())).thenAnswer(inv -> {
            Cv cv = withId(new Cv(user(inv.getArgument(2)), inv.getArgument(0), inv.getArgument(1)));
            cvOwners.put(cv.getId(), inv.getArgument(2));
            return cv;
        });
        when(candidates.apply(anyLong(), anyLong(), any())).thenAnswer(inv -> {
            assertThat(cvOwners).containsEntry(inv.getArgument(1), inv.getArgument(2));
            assertThat(postingOwners).containsKey(inv.<Long>getArgument(0));
            JobApplication application = withId(new JobApplication(null, new Cv(user("x"), "CV", "Java"), 50));
            applicationOwners.put(application.getId(), postingOwners.get(inv.<Long>getArgument(0)));
            return application;
        });
        when(hiring.changeStatus(anyLong(), any(), any())).thenAnswer(inv -> {
            assertThat(applicationOwners).containsEntry(inv.getArgument(0), inv.getArgument(2));
            return null;
        });

        service.load(ADMIN);

        assertThat(applicationOwners).hasSize(6);
        verify(hiring, times(5)).changeStatus(anyLong(), any(), any());
    }

    @Test
    void everyScreenGetsData() {
        service.load(ADMIN);

        verify(hiring, times(2)).createCompany(any(), any());
        verify(hiring, atLeastOnce()).close(anyLong(), any());
        verify(hiring, atLeastOnce()).addNote(anyLong(), any(), any());
        verify(candidates, times(2)).addCv(any(), any(), eq(DemoDataService.CANDIDATE));
        verify(candidates, atLeastOnce()).apply(anyLong(), anyLong(), eq(DemoDataService.CANDIDATE));
        ArgumentCaptor<ApplicationStatus> statuses = ArgumentCaptor.forClass(ApplicationStatus.class);
        verify(hiring, atLeastOnce()).changeStatus(anyLong(), statuses.capture(), any());
        assertThat(statuses.getAllValues())
                .contains(ApplicationStatus.INCELENIYOR, ApplicationStatus.KABUL, ApplicationStatus.RET);
    }

    @Test
    void historyBelongsToCandidateAndAdminAndLoginIsRestored() {
        Authentication before = SecurityContextHolder.getContext().getAuthentication();

        service.load(ADMIN);

        assertThat(historyOwners).containsExactly(DemoDataService.CANDIDATE, DemoDataService.CANDIDATE,
                DemoDataService.CANDIDATE, ADMIN, ADMIN);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isSameAs(before);
    }

    @Test
    void loginIsRestoredEvenWhenAnalysisFails() {
        when(scoring.analyzeAndSave(any(), any())).thenThrow(new IllegalStateException("veritabanı"));

        assertThatThrownBy(() -> service.load(ADMIN)).isInstanceOf(IllegalStateException.class);

        assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo(ADMIN);
    }

    @Test
    void secondLoadIsRejectedWithoutChanges() {
        service.load(ADMIN);

        assertThatIllegalArgumentException().isThrownBy(() -> service.load(ADMIN)).withMessageContaining("zaten");

        verify(hiring, times(2)).createCompany(any(), any());
    }

    @Test
    void existingAccountsAndCompanyAreKept() {
        registered.addAll(Set.of(DemoDataService.CANDIDATE, DemoDataService.HR));
        when(hiring.findCompany(DemoDataService.HR))
                .thenReturn(Optional.of(new Company("Benim Şirketim", user(DemoDataService.HR))));

        service.load(ADMIN);

        verify(userService, never()).register(any(), eq(DemoDataService.CANDIDATE), any(), any());
        verify(userService, never()).register(any(), eq(DemoDataService.HR), any(), any());
        verify(hiring, never()).createCompany(any(), eq(DemoDataService.HR));
        verify(hiring, atLeastOnce()).publish(any(), any(), eq(DemoDataService.HR));
    }

    /** Uydurma kişilerin hesabına kimse giremesin: şifreler rastgeledir ve hiçbir yerde gösterilmez. */
    @Test
    void createdAccountsGetDifferentRandomPasswords() {
        service.load(ADMIN);

        ArgumentCaptor<String> passwords = ArgumentCaptor.forClass(String.class);
        verify(userService, atLeastOnce()).register(any(), any(), passwords.capture(), any());
        assertThat(passwords.getAllValues()).doesNotHaveDuplicates().allMatch(password -> password.length() >= 32);
    }

    private <T> T withId(T entity) {
        ReflectionTestUtils.setField(entity, "id", ids.incrementAndGet());
        return entity;
    }

    private static UserAccount user(String email) {
        return new UserAccount(email, "Ad", "ozet", new Role(RoleName.ADAY));
    }

    private static Authentication login(String email) {
        return UsernamePasswordAuthenticationToken.authenticated(email, null, List.of());
    }
}
