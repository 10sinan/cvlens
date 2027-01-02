package com.cvlens.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;

import com.cvlens.e2e.pages.HomePage;
import com.cvlens.e2e.pages.LoginPage;
import com.cvlens.e2e.support.AbstractE2ETest;
import com.cvlens.model.RoleName;
import com.cvlens.repository.UserRepository;
import com.cvlens.service.UserService;
import com.cvlens.support.DatabaseCleaner;

/** Kayıt, giriş, çıkış ve yönetici sayfası gerçek tarayıcıda. */
class AccountE2ETest extends AbstractE2ETest {

    private static final String PASSWORD = "gizli-sifre-1";

    @Autowired
    private DatabaseCleaner database;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository users;

    private LoginPage login;

    @BeforeEach
    void startLoggedOut() {
        database.clean();
        driver.manage().deleteAllCookies();
        login = LoginPage.open(driver, baseUrl());
    }

    @Test
    void visitorRegistersLogsInAndLogsOut() {
        login.register("Ayşe Yılmaz", "ayse@example.com", PASSWORD);
        login.logIn("ayse@example.com", PASSWORD);

        assertThat(driver.findElement(By.id("current-user")).getText()).isEqualTo("ayse@example.com");
        assertThat(driver.findElements(By.id("nav-users"))).isEmpty();

        login.logOut();
        LoginPage.open(driver, baseUrl());
    }

    @Test
    void wrongPasswordShowsError() {
        userService.register("Ayşe", "ayse@example.com", PASSWORD, RoleName.ADAY);

        assertThat(login.logInExpectingError("ayse@example.com", "yanlis-sifre")).contains("hatalı");
    }

    @Test
    void userDoesNotSeeHistoryOfAnother() {
        userService.register("Ayşe", "ayse@example.com", PASSWORD, RoleName.ADAY);
        userService.register("Can", "can@example.com", PASSWORD, RoleName.ADAY);
        login.logIn("ayse@example.com", PASSWORD);
        HomePage.open(driver, baseUrl()).analyze("Java", "Java Docker");
        assertThat(driver.findElements(By.id("history-table"))).hasSize(1);
        login.logOut();

        login.logIn("can@example.com", PASSWORD);

        assertThat(driver.findElements(By.id("history-empty"))).hasSize(1);
    }

    @Test
    void adminGivesHrRole() {
        userService.register("Yönetici", "admin@example.com", PASSWORD, RoleName.ADMIN);
        userService.register("Ayşe", "ayse@example.com", PASSWORD, RoleName.ADAY);
        login.logIn("admin@example.com", PASSWORD);
        driver.findElement(By.id("nav-users")).click();
        WebDriverWait wait = new WebDriverWait(driver, java.time.Duration.ofSeconds(10));
        WebElement row = wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.cssSelector("tr[data-email='ayse@example.com']")));

        new Select(row.findElement(By.name("role"))).selectByValue("IK");
        row.findElement(By.tagName("button")).click();

        WebElement message = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("user-message")));
        assertThat(message.getText()).contains("ayse@example.com", "İK");
        assertThat(users.findByEmail("ayse@example.com").orElseThrow().getRole()).isEqualTo(RoleName.IK);
    }
}
