package com.cvlens.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.cvlens.model.RoleName;
import com.cvlens.service.UserService;

/**
 * Her rol için bir deneme hesabı açar. Şifre repoya yazılmaz, {@code CVLENS_DEMO_PASSWORD} ile verilir;
 * verilmezse hesap açılmaz (herkesin bildiği bir yönetici şifresi oluşmasın).
 */
@Component
public class DemoAccounts implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoAccounts.class);

    private final UserService userService;
    private final String password;

    public DemoAccounts(UserService userService, @Value("${cvlens.demo-password}") String password) {
        this.userService = userService;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (password.isBlank()) {
            log.info("CVLENS_DEMO_PASSWORD tanımlı değil; deneme ve yönetici hesapları açılmadı.");
            return;
        }
        userService.register("Deneme Aday", "aday@cvlens.local", password, RoleName.ADAY);
        userService.register("Deneme İK", "ik@cvlens.local", password, RoleName.IK);
        userService.register("Deneme Yönetici", "admin@cvlens.local", password, RoleName.ADMIN);
    }
}
