package com.cvlens.e2e.pages;

import java.time.Duration;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Giriş ve kayıt sayfalarının Page Object'i. */
public class LoginPage {

    private final WebDriver driver;
    private final WebDriverWait wait;

    private LoginPage(WebDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    /** Korunan ana sayfayı açar; girişe yönlendirilmeyi bekler. */
    public static LoginPage open(WebDriver driver, String baseUrl) {
        driver.get(baseUrl + "/");
        LoginPage page = new LoginPage(driver);
        page.waitFor("login-button");
        return page;
    }

    public void logIn(String email, String password) {
        submitLogin(email, password);
        waitFor("current-user");
    }

    public String logInExpectingError(String email, String password) {
        submitLogin(email, password);
        waitFor("login-error");
        return driver.findElement(By.id("login-error")).getText();
    }

    public void register(String fullName, String email, String password) {
        driver.findElement(By.id("register-link")).click();
        waitFor("register-button");
        type("full-name", fullName);
        type("email", email);
        type("password", password);
        driver.findElement(By.id("register-button")).click();
        waitFor("registered-message");
    }

    public void logOut() {
        driver.findElement(By.id("logout-button")).click();
        waitFor("logout-message");
    }

    private void submitLogin(String email, String password) {
        type("username", email);
        type("password", password);
        driver.findElement(By.id("login-button")).click();
    }

    private void type(String id, String text) {
        driver.findElement(By.id(id)).sendKeys(text);
    }

    private void waitFor(String id) {
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id(id)));
    }
}
