package com.cvlens.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.cvlens.repository.AnalysisRepository;

/**
 * Uygulamayı gerçek bir portta başlatıp headless Chrome ile kullanıcı senaryolarını uçtan uca test eder.
 * Chrome bulunamazsa yerelde testler atlanır; CI ortamında (CI ortam değişkeni varsa) ise hata verir.
 */
@Tag("e2e")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AnalysisE2ETest {

    private static WebDriver driver;

    @LocalServerPort
    private int port;

    @Autowired
    private AnalysisRepository repository;

    @BeforeAll
    static void startBrowser() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless=new", "--no-sandbox", "--disable-dev-shm-usage", "--window-size=1280,1024");
        try {
            driver = new ChromeDriver(options);
        } catch (RuntimeException e) {
            if (System.getenv("CI") != null) {
                throw e;
            }
            Assumptions.abort("Chrome başlatılamadı, E2E testleri atlanıyor: " + e.getMessage());
        }
    }

    @AfterAll
    static void stopBrowser() {
        if (driver != null) {
            driver.quit();
        }
    }

    @BeforeEach
    void openHomePage() {
        repository.deleteAll();
        driver.get("http://localhost:" + port + "/");
    }

    @Test
    void analyzeShowsScoreAndKeywords() {
        submit("Java ve Spring Boot geliştiricisiyim.", "Java, Spring, Docker, Kubernetes");

        waitFor(By.id("result-card"));
        assertThat(driver.findElement(By.id("match-score")).getText()).isEqualTo("50");
        assertThat(texts(By.cssSelector("#matched-keywords li"))).containsExactly("java", "spring");
        assertThat(texts(By.cssSelector("#missing-keywords li"))).containsExactly("docker", "kubernetes");
    }

    @Test
    void analysisAppearsInHistory() {
        assertThat(driver.findElements(By.id("history-empty"))).hasSize(1);

        submit("Java", "Java Docker");

        waitFor(By.id("history-table"));
        List<WebElement> rows = driver.findElements(By.cssSelector("#history-table .history-row"));
        assertThat(rows).hasSize(1);
        assertThat(rows.getFirst().findElement(By.className("history-score")).getText()).isEqualTo("50%");
    }

    @Test
    void emptyCvShowsError() {
        submit("", "Java");

        WebElement error = waitFor(By.id("error-message"));
        assertThat(error.getText()).isNotBlank();
        assertThat(driver.findElements(By.id("result-card"))).isEmpty();
    }

    private void submit(String cv, String job) {
        driver.findElement(By.id("cv-text")).sendKeys(cv);
        driver.findElement(By.id("job-text")).sendKeys(job);
        driver.findElement(By.id("analyze-button")).click();
    }

    private WebElement waitFor(By locator) {
        return new WebDriverWait(driver, Duration.ofSeconds(10))
                .until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    private List<String> texts(By locator) {
        return driver.findElements(locator).stream().map(WebElement::getText).toList();
    }
}
