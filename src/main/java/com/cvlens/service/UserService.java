package com.cvlens.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cvlens.model.Role;
import com.cvlens.model.RoleName;
import com.cvlens.model.UserAccount;
import com.cvlens.repository.RoleRepository;
import com.cvlens.repository.UserRepository;

/** Kayıt, giriş için kullanıcı okuma ve rol yönetimi. */
@Service
public class UserService implements UserDetailsService {

    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    private static final int MAX_EMAIL = 254;
    private static final int MAX_NAME = 100;
    private static final int MIN_PASSWORD = 8;
    /** BCrypt'in kabul ettiği en uzun şifre (bayt). */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    public UserService(UserRepository users, RoleRepository roles, PasswordEncoder passwordEncoder,
                       AuditService audit) {
        this.users = users;
        this.roles = roles;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    /**
     * Yeni kullanıcı oluşturur. Kayıt formu her zaman {@link RoleName#ADAY} verir; diğer rolleri yönetici atar.
     *
     * @throws IllegalArgumentException bilgiler geçersizse veya e-posta kayıtlıysa
     */
    @Transactional
    public UserAccount register(String fullName, String email, String password, RoleName role) {
        String name = fullName == null ? "" : fullName.strip();
        if (name.isEmpty() || name.length() > MAX_NAME) {
            throw new IllegalArgumentException("Ad soyad boş olamaz ve en fazla 100 karakter olabilir.");
        }
        String normalizedEmail = normalize(email);
        if (normalizedEmail.length() > MAX_EMAIL || !EMAIL.matcher(normalizedEmail).matches()) {
            throw new IllegalArgumentException("Geçerli bir e-posta adresi girin.");
        }
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new IllegalArgumentException("Şifre en az 8 karakter olmalı.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new IllegalArgumentException("Şifre çok uzun.");
        }
        if (users.findByEmail(normalizedEmail).isPresent()) {
            throw new IllegalArgumentException("Bu e-posta adresi zaten kayıtlı.");
        }
        return users.save(new UserAccount(normalizedEmail, name, passwordEncoder.encode(password), role(role)));
    }

    @Transactional(readOnly = true)
    public List<UserAccount> findAll() {
        return users.findAllByOrderByEmail();
    }

    /**
     * @param actingEmail işlemi yapan yönetici; sistem yöneticisiz kalmasın diye kendi rolünü değiştiremez
     * @throws IllegalArgumentException kullanıcı yoksa veya yönetici kendi rolünü değiştirmek isterse
     */
    @Transactional
    public UserAccount changeRole(long userId, RoleName role, String actingEmail) {
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Kullanıcı bulunamadı."));
        if (user.getEmail().equals(actingEmail)) {
            throw new IllegalArgumentException("Kendi rolünüzü değiştiremezsiniz.");
        }
        user.changeRole(role(role));
        audit.log(actingEmail, "Rol değiştirdi: " + user.getEmail() + " → " + role.getLabel());
        return user;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        UserAccount user = users.findByEmail(normalize(email))
                .orElseThrow(() -> new UsernameNotFoundException("Kullanıcı bulunamadı."));
        return User.withUsername(user.getEmail()).password(user.getPasswordHash()).roles(user.getRole().name()).build();
    }

    private Role role(RoleName name) {
        return roles.findByName(name).orElseGet(() -> roles.save(new Role(name)));
    }

    private static String normalize(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }
}
