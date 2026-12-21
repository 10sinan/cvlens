package com.cvlens.e2e.support;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;

import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;

/**
 * Bir E2E testi başarısız olduğunda tarayıcının o anki ekran görüntüsünü (.png) ve
 * sayfa kaynağını (.html) {@code target/e2e-screenshots/} altına kaydeder.
 * CI bu klasörü artifact olarak yükler; hatanın nedeni sayfaya bakarak görülebilir.
 *
 * <p>{@code AfterTestExecutionCallback} test metodundan hemen sonra, {@code @AfterEach}'ten önce
 * çalışır; böylece tarayıcı hâlâ hatanın oluştuğu sayfadadır.
 */
public class ScreenshotOnFailureExtension implements AfterTestExecutionCallback {

    public static final Path OUTPUT_DIR = Path.of("target", "e2e-screenshots");

    private final Supplier<WebDriver> driverSupplier;

    public ScreenshotOnFailureExtension(Supplier<WebDriver> driverSupplier) {
        this.driverSupplier = driverSupplier;
    }

    @Override
    public void afterTestExecution(ExtensionContext context) {
        if (context.getExecutionException().isEmpty()) {
            return;
        }
        WebDriver driver = driverSupplier.get();
        if (driver == null) {
            return;
        }
        String name = context.getRequiredTestClass().getSimpleName() + "_" + context.getRequiredTestMethod().getName();
        try {
            Files.createDirectories(OUTPUT_DIR);
            if (driver instanceof TakesScreenshot camera) {
                Files.write(OUTPUT_DIR.resolve(name + ".png"), camera.getScreenshotAs(OutputType.BYTES));
            }
            Files.writeString(OUTPUT_DIR.resolve(name + ".html"), driver.getPageSource(), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            // Ekran görüntüsü alınamaması asıl test hatasını gölgelememeli.
            System.err.println("E2E ekran görüntüsü kaydedilemedi (" + name + "): " + e.getMessage());
        }
    }
}
