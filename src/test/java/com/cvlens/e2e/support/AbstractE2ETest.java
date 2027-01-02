package com.cvlens.e2e.support;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import com.cvlens.e2e.pages.LoginPage;
import com.cvlens.model.RoleName;
import com.cvlens.repository.AnalysisRepository;
import com.cvlens.repository.UserRepository;
import com.cvlens.service.UserService;

/**
 * Tüm Selenium E2E testlerinin ortak tabanı: uygulamayı gerçek bir portta başlatır, headless Chrome'u
 * açıp kapatır, her testten önce veritabanını temizler, aday olarak giriş yapar ve başarısız testlerde ekran görüntüsü alır.
 * Chrome bulunamazsa yerelde testler atlanır; CI ortamında (CI ortam değişkeni varsa) ise hata verir.
 */
@Tag("e2e")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class AbstractE2ETest {

    protected static WebDriver driver;

    @RegisterExtension
    static final ScreenshotOnFailureExtension SCREENSHOT_ON_FAILURE = new ScreenshotOnFailureExtension(() -> driver);

    @LocalServerPort
    private int port;

    @Autowired
    private AnalysisRepository repository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService accounts;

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
            driver = null;
        }
    }

    @BeforeEach
    void cleanDatabaseAndLogIn() {
        repository.deleteAll();
        userRepository.deleteAll();
        accounts.register("Test Adayı", "aday@example.com", "test-sifresi", RoleName.ADAY);
        driver.manage().deleteAllCookies();
        LoginPage.open(driver, baseUrl()).logIn("aday@example.com", "test-sifresi");
    }

    protected String baseUrl() {
        return "http://localhost:" + port;
    }
}
