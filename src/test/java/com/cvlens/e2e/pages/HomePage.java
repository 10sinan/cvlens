package com.cvlens.e2e.pages;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * Ana sayfanın (analiz formu, sonuç kartı, geçmiş tablosu) Page Object'i.
 * Testler sayfadaki elemanlara doğrudan değil, bu sınıfın metotları üzerinden erişir;
 * böylece arayüz değişirse sadece burası güncellenir. Bekleme (wait) mantığı da burada durur,
 * doğrulamalar (assert) ise testlerde kalır.
 */
public class HomePage {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private static final By CV_TEXT = By.id("cv-text");
    private static final By JOB_TEXT = By.id("job-text");
    private static final By CV_FILE = By.id("cv-file");
    private static final By CV_FILE_INFO = By.id("cv-file-info");
    private static final By JOB_URL = By.id("job-url");
    private static final By JOB_URL_INFO = By.id("job-url-info");
    private static final By USE_AI = By.id("use-ai");
    private static final By AI_NOTICE = By.id("ai-notice");
    private static final By AI_SCORE = By.id("ai-score");
    private static final By AI_SUGGESTIONS = By.cssSelector("#ai-suggestions li");
    private static final By HISTORY_AI_SCORE = By.className("history-ai-score");
    private static final By ANALYZE_BUTTON = By.id("analyze-button");
    private static final By ERROR_MESSAGE = By.id("error-message");
    private static final By RESULT_CARD = By.id("result-card");
    private static final By MATCH_SCORE = By.id("match-score");
    private static final By GENERAL_MATCH_NOTE = By.id("general-match-note");
    private static final By MATCHED_KEYWORDS = By.cssSelector("#matched-keywords li");
    private static final By MISSING_KEYWORDS = By.cssSelector("#missing-keywords li");
    private static final By HISTORY_EMPTY = By.id("history-empty");
    private static final By HISTORY_TABLE = By.id("history-table");
    private static final By HISTORY_ROWS = By.cssSelector("#history-table .history-row");
    private static final By HISTORY_SCORE = By.className("history-score");

    private final WebDriver driver;
    private final WebDriverWait wait;

    private HomePage(WebDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, TIMEOUT);
    }

    /** Ana sayfayı açar ve formun yüklendiğini bekler. */
    public static HomePage open(WebDriver driver, String baseUrl) {
        driver.get(baseUrl + "/");
        HomePage page = new HomePage(driver);
        page.wait.until(ExpectedConditions.visibilityOfElementLocated(ANALYZE_BUTTON));
        return page;
    }

    /** CV ve ilan metnini girip formu gönderir; sayfa yeniden yüklenince formun gelmesini bekler. */
    public HomePage analyze(String cvText, String jobText) {
        driver.findElement(CV_TEXT).sendKeys(cvText);
        driver.findElement(JOB_TEXT).sendKeys(jobText);
        return submit();
    }

    /** CV olarak bir PDF dosyası seçip ilan metniyle formu gönderir. */
    public HomePage analyzeWithPdf(Path pdfFile, String jobText) {
        driver.findElement(CV_FILE).sendKeys(pdfFile.toAbsolutePath().toString());
        driver.findElement(JOB_TEXT).sendKeys(jobText);
        return submit();
    }

    /** Metinleri girip boyut sınırını aşan bir PDF ile göndermeyi dener; hata mesajı görünene kadar bekler. */
    public HomePage tryOversizedPdf(Path pdfFile, String cvText, String jobText) {
        driver.findElement(CV_FILE).sendKeys(pdfFile.toAbsolutePath().toString());
        driver.findElement(CV_TEXT).sendKeys(cvText);
        driver.findElement(JOB_TEXT).sendKeys(jobText);
        // submit() kullanılmaz: form gönderilmeden reddedilirse sayfa yenilenmez.
        driver.findElement(ANALYZE_BUTTON).click();
        visible(ERROR_MESSAGE);
        return this;
    }

    /** CV metnini ve ilan linkini girip formu gönderir. */
    public HomePage analyzeWithJobLink(String cvText, String jobUrl) {
        driver.findElement(CV_TEXT).sendKeys(cvText);
        driver.findElement(JOB_URL).sendKeys(jobUrl);
        return submit();
    }

    /** Metinleri girip yapay zekâ kutusunu işaretleyerek formu gönderir. */
    public HomePage analyzeWithAi(String cvText, String jobText) {
        driver.findElement(USE_AI).click();
        return analyze(cvText, jobText);
    }

    /**
     * Metinleri tuş vuruşu yerine doğrudan alana yazıp gönderir. ChromeDriver'ın {@code sendKeys} metodu emoji
     * kabul etmez, sekme karakteri de alan değiştirir; içeriği önceden bilinmeyen metinler böyle girilir.
     */
    public HomePage analyzeRaw(String cvText, String jobText, boolean useAi) {
        setValue(CV_TEXT, cvText);
        setValue(JOB_TEXT, jobText);
        if (useAi) {
            driver.findElement(USE_AI).click();
        }
        return submit();
    }

    private void setValue(By locator, String value) {
        ((JavascriptExecutor) driver).executeScript("arguments[0].value = arguments[1]",
                driver.findElement(locator), value);
    }

    public boolean isAiSelected() {
        return driver.findElement(USE_AI).isSelected();
    }

    /** Formdaki diğer alanlara dokunmadan sadece ilan metnini yazıp yeniden gönderir. */
    public HomePage retryWithJobText(String jobText) {
        WebElement field = driver.findElement(JOB_TEXT);
        field.clear();
        field.sendKeys(jobText);
        return submit();
    }

    /** İlan metin alanında duran metin (link girildiyse linkten okunan metin). */
    public String jobText() {
        return driver.findElement(JOB_TEXT).getAttribute("value");
    }

    /** Link alanında duran değer. */
    public String jobUrl() {
        return driver.findElement(JOB_URL).getAttribute("value");
    }

    /** "https://... adresinden okunan metin" bilgi satırı. */
    public String jobUrlInfo() {
        return visible(JOB_URL_INFO).getText();
    }

    /** Analizden sonra CV metin alanında duran metin (PDF yüklendiyse PDF'ten okunan metin). */
    public String cvText() {
        return driver.findElement(CV_TEXT).getAttribute("value");
    }

    /** "x.pdf dosyasından okunan metin" bilgi satırı. */
    public String cvFileInfo() {
        return visible(CV_FILE_INFO).getText();
    }

    private HomePage submit() {
        WebElement oldButton = driver.findElement(ANALYZE_BUTTON);
        oldButton.click();
        // Sayfa tam yenilenirken Chrome "stale element" yerine genel bir WebDriverException dönebiliyor;
        // yok sayılınca bir sonraki yoklamada eleman stale görünür.
        new WebDriverWait(driver, TIMEOUT).ignoring(WebDriverException.class)
                .until(ExpectedConditions.stalenessOf(oldButton));
        wait.until(ExpectedConditions.visibilityOfElementLocated(ANALYZE_BUTTON));
        return this;
    }

    public boolean hasResult() {
        return !driver.findElements(RESULT_CARD).isEmpty();
    }

    /** Hata kutusu var mı; {@link #errorMessage()} gibi beklemez. */
    public boolean hasError() {
        return !driver.findElements(ERROR_MESSAGE).isEmpty();
    }

    public boolean hasAiNotice() {
        return !driver.findElements(AI_NOTICE).isEmpty();
    }

    /** Sonuç kartındaki uyum yüzdesi (ör. "50"). */
    public String matchScore() {
        return visible(RESULT_CARD).findElement(MATCH_SCORE).getText();
    }

    /** İlanda yeterince beceri bulunamadığı için genel kelimelerin puanlandığını söyleyen not. */
    public boolean hasGeneralMatchNote() {
        return !visible(RESULT_CARD).findElements(GENERAL_MATCH_NOTE).isEmpty();
    }

    /** Gemini uygunluk puanı (ör. "72"). */
    public String aiScore() {
        return visible(AI_SCORE).getText();
    }

    public List<String> aiSuggestions() {
        visible(RESULT_CARD);
        return texts(AI_SUGGESTIONS);
    }

    /** Yapay zekâ değerlendirmesi alınamadığında gösterilen açıklama. */
    public String aiNotice() {
        return visible(AI_NOTICE).getText();
    }

    public List<String> matchedKeywords() {
        visible(RESULT_CARD);
        return texts(MATCHED_KEYWORDS);
    }

    public List<String> missingKeywords() {
        visible(RESULT_CARD);
        return texts(MISSING_KEYWORDS);
    }

    /** Hata kutusundaki mesaj; hata kutusu görünene kadar bekler. */
    public String errorMessage() {
        return visible(ERROR_MESSAGE).getText();
    }

    public boolean isHistoryEmpty() {
        return !driver.findElements(HISTORY_EMPTY).isEmpty();
    }

    /** Geçmiş tablosundaki her satırın uyum sütunu (ör. "50%"), yeniden eskiye. */
    public List<String> historyScores() {
        visible(HISTORY_TABLE);
        return driver.findElements(HISTORY_ROWS).stream()
                .map(row -> row.findElement(HISTORY_SCORE).getText())
                .toList();
    }

    /** Geçmiş tablosundaki her satırın yapay zekâ puanı (ör. "72%", yoksa "—"), yeniden eskiye. */
    public List<String> historyAiScores() {
        visible(HISTORY_TABLE);
        return texts(HISTORY_AI_SCORE);
    }

    private WebElement visible(By locator) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    private List<String> texts(By locator) {
        return driver.findElements(locator).stream().map(WebElement::getText).toList();
    }
}
