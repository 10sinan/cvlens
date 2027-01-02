package com.cvlens.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;

import com.cvlens.e2e.pages.LoginPage;
import com.cvlens.e2e.support.AbstractE2ETest;
import com.cvlens.model.RoleName;
import com.cvlens.service.CandidateService;
import com.cvlens.service.HiringService;
import com.cvlens.service.UserService;

/** İlan, CV, başvuru ve işlem kaydı sayfaları gerçek tarayıcıda. Testler aday olarak giriş yapmış başlar. */
class RecruitmentE2ETest extends AbstractE2ETest {

    private static final String CANDIDATE = "aday@example.com";
    private static final String HR = "ik@example.com";
    private static final String PASSWORD = "gizli-sifre-1";

    @Autowired
    private UserService users;

    @Autowired
    private HiringService hiring;

    @Autowired
    private CandidateService candidates;

    @BeforeEach
    void createHrUser() {
        users.register("Can", HR, PASSWORD, RoleName.IK);
    }

    @Test
    void hrPublishesAndClosesPosting() {
        logInAs(HR);
        click("nav-hr");
        type("company-name", "Örnek A.Ş.");
        click("save-company");
        assertThat(text("company-title")).isEqualTo("Örnek A.Ş.");
        type("title", "Java Geliştirici");
        type("description", "Java, Spring, Docker");
        click("publish-button");
        assertThat(text("hr-postings")).contains("Java Geliştirici", "Açık");

        click("nav-postings");
        assertThat(text("postings-table")).contains("Java Geliştirici", "Örnek A.Ş.", "docker");

        click("nav-hr");
        visible(By.cssSelector("#hr-postings button")).click();
        assertThat(text("message")).contains("kapatıldı");
        assertThat(text("hr-postings")).contains("Kapalı");
    }

    @Test
    void candidateAddsAndDeletesCv() {
        openHome();
        click("nav-cvs");
        type("title", "Java CV");
        type("text", "Java Spring");
        click("save-cv");
        assertThat(text("cvs-table")).contains("Java CV");

        visible(By.cssSelector(".cv-row button")).click();

        assertThat(text("cvs-empty")).isNotBlank();
    }

    @Test
    void candidateAppliesToPosting() {
        publishPosting();
        candidates.addCv("Java CV", "Java Spring", CANDIDATE);
        openHome();
        click("nav-postings");
        visible(By.linkText("Java Geliştirici")).click();
        assertThat(text("posting-title")).isEqualTo("Java Geliştirici");

        click("apply-button");

        assertThat(text("applications-table")).contains("Java Geliştirici", "50%", "Yeni");
        assertThat(text("message")).contains("%50");
    }

    @Test
    void hrChangesStatusAndAddsNote() {
        long postingId = publishPosting();
        long cvId = candidates.addCv("Java CV", "Java Spring", CANDIDATE).getId();
        candidates.apply(postingId, cvId, CANDIDATE);
        logInAs(HR);
        click("nav-hr");
        visible(By.linkText("Java Geliştirici")).click();
        assertThat(visible(By.className("applicant")).getText()).contains("Test Adayı", "50%");

        new Select(visible(By.cssSelector(".status-form select"))).selectByValue("INCELENIYOR");
        visible(By.cssSelector(".status-form button")).click();
        assertThat(text("message")).contains("durumu");
        assertThat(visible(By.cssSelector(".applicant .status")).getText()).isEqualTo("İnceleniyor");

        visible(By.cssSelector(".note-form input[name=text]")).sendKeys("Görüşmeye çağır");
        visible(By.cssSelector(".note-form button")).click();
        assertThat(visible(By.className("note")).getText()).isEqualTo("Görüşmeye çağır");
    }

    @Test
    void adminReadsAuditLog() {
        publishPosting();
        users.register("Yönetici", "admin@example.com", PASSWORD, RoleName.ADMIN);
        logInAs("admin@example.com");

        click("nav-logs");

        assertThat(text("logs-table")).contains(HR, "İlan yayımladı: Java Geliştirici");
    }

    @Test
    void adminFillsScreensWithDemoData() {
        users.register("Yönetici", "admin@example.com", PASSWORD, RoleName.ADMIN);
        logInAs("admin@example.com");
        click("nav-users");

        click("demo-button");

        assertThat(text("user-message")).contains("Demo");
        click("nav-postings");
        assertThat(text("postings-table")).contains("Java Backend Geliştirici", "Kuzey Yazılım", "Pusula Teknoloji");
    }

    private long publishPosting() {
        hiring.createCompany("Örnek A.Ş.", HR);
        return hiring.publish("Java Geliştirici", "Java Spring Docker Kubernetes", HR).getId();
    }

    private void logInAs(String email) {
        driver.manage().deleteAllCookies();
        LoginPage.open(driver, baseUrl()).logIn(email, PASSWORD);
    }

    private void openHome() {
        driver.get(baseUrl() + "/");
    }

    private void click(String id) {
        visible(By.id(id)).click();
    }

    private void type(String id, String text) {
        visible(By.id(id)).sendKeys(text);
    }

    private String text(String id) {
        return visible(By.id(id)).getText();
    }

    private static WebElement visible(By by) {
        return new WebDriverWait(driver, Duration.ofSeconds(10))
                .until(ExpectedConditions.visibilityOfElementLocated(by));
    }
}
