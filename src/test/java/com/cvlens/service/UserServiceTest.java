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
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.cvlens.model.Role;
import com.cvlens.model.RoleName;
import com.cvlens.model.UserAccount;
import com.cvlens.repository.RoleRepository;
import com.cvlens.repository.UserRepository;

class UserServiceTest {

    private static final String EMAIL = "ayse@example.com";
    private static final String PASSWORD = "12345678";

    private final UserRepository users = mock(UserRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final AuditService audit = mock(AuditService.class);
    private final UserService service = new UserService(users, roles, encoder, audit);

    @BeforeEach
    void setUp() {
        when(users.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(roles.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(encoder.encode(any())).thenReturn("ozet");
    }

    @Test
    void registerNormalizesEmailAndStoresOnlyPasswordHash() {
        UserAccount user = service.register(" Ayşe ", " AYSE@Example.com ", PASSWORD, RoleName.ADAY);

        assertThat(user.getFullName()).isEqualTo("Ayşe");
        assertThat(user.getEmail()).isEqualTo(EMAIL);
        assertThat(user.getPasswordHash()).isEqualTo("ozet");
        assertThat(user.getRole()).isEqualTo(RoleName.ADAY);
        verify(encoder).encode(PASSWORD);
    }

    @Test
    void existingRoleIsReused() {
        when(roles.findByName(RoleName.IK)).thenReturn(Optional.of(new Role(RoleName.IK)));

        assertThat(service.register("Ayşe", EMAIL, PASSWORD, RoleName.IK).getRole()).isEqualTo(RoleName.IK);
        verify(roles, never()).save(any());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "ayse", "ayse@", "@example.com", "ayse@example", "a b@example.com", "a@b@example.com"})
    void invalidEmailIsRejected(String email) {
        assertRejected("Ayşe", email, PASSWORD, "e-posta");
    }

    @Test
    void emailLengthLimit() {
        String longest = "a".repeat(242) + "@example.com";
        assertThat(service.register("Ayşe", longest, PASSWORD, RoleName.ADAY).getEmail()).hasSize(254);
        assertRejected("Ayşe", "a" + longest, PASSWORD, "e-posta");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void blankNameIsRejected(String name) {
        assertRejected(name, EMAIL, PASSWORD, "Ad soyad");
    }

    @Test
    void nameLengthLimit() {
        assertThat(service.register("a".repeat(100), EMAIL, PASSWORD, RoleName.ADAY).getFullName()).hasSize(100);
        assertRejected("a".repeat(101), EMAIL, PASSWORD, "Ad soyad");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "1234567"})
    void shortPasswordIsRejected(String password) {
        assertRejected("Ayşe", EMAIL, password, "en az 8");
    }

    /** BCrypt sınırı karakter değil bayttır: "ş" iki bayt tutar. */
    @Test
    void passwordLimitIsMeasuredInBytes() {
        assertThat(service.register("Ayşe", EMAIL, "ş".repeat(36), RoleName.ADAY)).isNotNull();
        assertRejected("Ayşe", EMAIL, "ş".repeat(36) + "a", "çok uzun");
    }

    @Test
    void registeredEmailIsRejectedRegardlessOfCase() {
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user(RoleName.ADAY)));

        assertRejected("Ayşe", "AYSE@example.com", PASSWORD, "zaten kayıtlı");
    }

    @Test
    void roleOfAnotherUserIsChanged() {
        when(users.findById(7L)).thenReturn(Optional.of(user(RoleName.ADAY)));

        assertThat(service.changeRole(7, RoleName.IK, "admin@example.com").getRole()).isEqualTo(RoleName.IK);
        verify(audit).log("admin@example.com", "Rol değiştirdi: ayse@example.com → İK");
    }

    @Test
    void ownRoleCannotBeChanged() {
        UserAccount admin = user(RoleName.ADMIN);
        when(users.findById(7L)).thenReturn(Optional.of(admin));

        assertThatIllegalArgumentException().isThrownBy(() -> service.changeRole(7, RoleName.ADAY, EMAIL))
                .withMessageContaining("Kendi rolünüzü");
        assertThat(admin.getRole()).isEqualTo(RoleName.ADMIN);
    }

    @Test
    void roleOfUnknownUserCannotBeChanged() {
        assertThatIllegalArgumentException().isThrownBy(() -> service.changeRole(7, RoleName.IK, EMAIL))
                .withMessageContaining("bulunamadı");
    }

    @Test
    void loginDetailsCarryHashAndRole() {
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user(RoleName.ADMIN)));

        UserDetails details = service.loadUserByUsername(" AYSE@example.com");

        assertThat(details.getUsername()).isEqualTo(EMAIL);
        assertThat(details.getPassword()).isEqualTo("ozet");
        assertThat(details.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");
    }

    @Test
    void unknownUserCannotLogIn() {
        assertThatThrownBy(() -> service.loadUserByUsername(EMAIL)).isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void usersAreListedByEmail() {
        List<UserAccount> sorted = List.of(user(RoleName.ADAY));
        when(users.findAllByOrderByEmail()).thenReturn(sorted);

        assertThat(service.findAll()).isEqualTo(sorted);
    }

    private void assertRejected(String name, String email, String password, String message) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> service.register(name, email, password, RoleName.ADAY))
                .withMessageContaining(message);
    }

    private static UserAccount user(RoleName role) {
        return new UserAccount(EMAIL, "Ayşe", "ozet", new Role(role));
    }
}
