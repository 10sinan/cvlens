package com.cvlens.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.cvlens.support.FakeJobSite;

/** Gerçek internete çıkmaz: sayfalar {@link FakeJobSite}'tan gelir, alan adları sahte çözümleyiciyle çözülür. */
class JobPostingFetcherTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final JobPostingFetcher fetcher = new JobPostingFetcher(TIMEOUT, true);
    private FakeJobSite site;

    @BeforeEach
    void startSite() {
        site = new FakeJobSite();
    }

    @AfterEach
    void stopSite() {
        site.close();
    }

    // --- Metin çıkarma ---

    @Test
    void extractsReadableTextWithTurkishCharacters() {
        String url = site.page("/ilan", "<h1>Yazılım Geliştirici</h1><p>İstanbul'da <b>Java</b> ve\n Spring&nbsp;Boot</p>");

        assertThat(fetcher.fetchText("  " + url + " ")).isEqualTo("Yazılım Geliştirici\nİstanbul'da Java ve Spring Boot");
    }

    @Test
    void keepsAdjacentBlocksAsSeparateWords() {
        String url = site.page("/ilan", "<table><tr><td>Java</td><td>Spring</td></tr></table>"
                + "<ul><li>Docker</li><li>Git</li></ul>SQL<br>Linux");

        assertThat(fetcher.fetchText(url)).isEqualTo("Java\nSpring\nDocker\nGit\nSQL\nLinux");
    }

    @Test
    void startsNewLineWhenBlockFollowsText() {
        String url = site.page("/ilan", "Java<div>Spring</div>");

        assertThat(fetcher.fetchText(url)).isEqualTo("Java\nSpring");
    }

    @Test
    void dropsMenusScriptsAndFooters() {
        String url = site.page("/ilan", "<nav>Menü</nav><script>var x;</script><style>p{}</style><p>Java</p>"
                + "<aside>Reklam</aside><button>Başvur</button><footer>Çerez politikası</footer>");

        assertThat(fetcher.fetchText(url)).isEqualTo("Java");
    }

    @Test
    void prefersMainContentOverRestOfPage() {
        String url = site.page("/ilan", "<div>Üye girişi</div><main><h1>Java Geliştirici</h1></main>");

        assertThat(fetcher.fetchText(url)).isEqualTo("Java Geliştirici");
    }

    @Test
    void ignoresEmptyMainAndUsesSingleArticle() {
        String url = site.page("/ilan", "<main></main><div>Üye girişi</div><article>Java</article>");

        assertThat(fetcher.fetchText(url)).isEqualTo("Java");
    }

    @Test
    void usesWholeBodyWhenThereAreSeveralArticles() {
        String url = site.page("/ilan", "<p>Java</p><article>İlan 1</article><article>İlan 2</article>");

        assertThat(fetcher.fetchText(url)).isEqualTo("Java\nİlan 1\nİlan 2");
    }

    @Test
    void honoursCharsetFromContentType() {
        byte[] body = "<p>Şişli, İstanbul: yazılım geliştirici</p>".getBytes(Charset.forName("windows-1254"));
        String url = site.respond("/ilan", 200, "text/html; charset=windows-1254", body);

        assertThat(fetcher.fetchText(url)).isEqualTo("Şişli, İstanbul: yazılım geliştirici");
    }

    @Test
    void rejectsPageWithoutText() {
        String url = site.page("/ilan", "<div id=\"root\"></div><script>render()</script>");

        assertFails(url, "okunabilir ilan metni bulunamadı");
    }

    // --- Site hataları ---

    @ParameterizedTest
    @CsvSource({"401,izin vermiyor", "403,izin vermiyor", "429,izin vermiyor", "999,izin vermiyor",
            "404,bulunamadı", "410,bulunamadı", "300,hata döndürdü", "500,hata döndürdü", "503,hata döndürdü"})
    void explainsHttpErrors(int status, String message) {
        String url = site.respond("/ilan", status, "text/html", "<p>Java</p>".getBytes(StandardCharsets.UTF_8));

        assertFails(url, message, "HTTP " + status);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"application/pdf", "text/plain", "application/json"})
    void rejectsNonHtmlContent(String contentType) {
        String url = site.respond("/ilan", 200, contentType, "Java".getBytes(StandardCharsets.UTF_8));

        assertFails(url, "web sayfasına gitmiyor");
    }

    @Test
    void acceptsPageAtSizeLimitAndRejectsOneByteMore() {
        String atLimit = site.respond("/sinirda", 200, "text/html", htmlOfSize(JobPostingFetcher.MAX_BODY_BYTES));
        String overLimit = site.respond("/buyuk", 200, "text/html", htmlOfSize(JobPostingFetcher.MAX_BODY_BYTES + 1));

        assertThat(fetcher.fetchText(atLimit)).isEqualTo("Java");
        assertFails(overLimit, "çok büyük");
    }

    @Test
    @Timeout(10)
    void givesUpWhenSiteDoesNotRespond() {
        assertTimesOut(site.slow("/yavas", 20_000));
    }

    @Test
    @Timeout(10)
    void givesUpWhenBodyNeverCompletes() {
        assertTimesOut(site.stalledBody("/yarim", 20_000));
    }

    @Test
    void explainsConnectionFailure() {
        String url = site.url("/ilan");
        site.close();

        assertFails(url, "bağlanılamadı");
    }

    /** Kesilen indirme istisna fırlatmaz; kesilme bayrağı çağırana geri bırakılır. */
    @Test
    @Timeout(10)
    void interruptedDownloadKeepsInterruptFlag() {
        // Yanıt gecikir; yanıt hazır olsaydı bekleme kesilme bayrağına bakmadan dönebilirdi.
        String url = site.slow("/yavas", 20_000);
        Thread.currentThread().interrupt();
        boolean stillInterrupted;
        try {
            assertFails(url, "zamanında yanıt vermedi");
        } finally {
            stillInterrupted = Thread.interrupted();
        }

        assertThat(stillInterrupted).isTrue();
    }

    @Test
    void explainsUnknownHost() {
        JobPostingFetcher offline = new JobPostingFetcher(TIMEOUT, false, host -> {
            throw new UnknownHostException(host);
        });

        assertThatThrownBy(() -> offline.fetchText("https://yok.example/ilan"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("site bulunamadı");
    }

    // --- Link doğrulama ---

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void rejectsBlankLink(String url) {
        assertThatThrownBy(() -> fetcher.fetchText(url))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("boş olamaz");
    }

    @ParameterizedTest
    @ValueSource(strings = {"www.ornek.com/ilan", "ftp://ornek.com/ilan", "file:///etc/passwd",
            "javascript:alert(1)", "http://", "http:///ilan", "https://ornek.com/bo şluk",
            "http://127.0.0.1:99999/"})
    void rejectsInvalidLink(String url) {
        assertThatThrownBy(() -> fetcher.fetchText(url))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("İlan linki geçersiz");
    }

    @Test
    void acceptsHighestValidPort() {
        // 65535 geçerli bir port: link reddedilmez, bağlantı denenir (orada dinleyen olmadığı için kurulamaz).
        assertThatThrownBy(() -> fetcher.fetchText("http://127.0.0.1:65535/"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageNotContaining("geçersiz");
    }

    // --- Yönlendirme ---

    @Test
    void followsRelativeRedirects() {
        site.page("/yeni", "<p>Java</p>");

        assertThat(fetcher.fetchText(site.redirect("/eski", "/yeni"))).isEqualTo("Java");
    }

    /** Yolsuz adreste "yeni" hedefi "http://site/yeni" olmalı, "http://siteyeni" (başka bir site) değil. */
    @Test
    void followsRelativeRedirectFromLinkWithoutPath() {
        site.redirect("/", "yeni");
        site.page("/yeni", "<p>Java</p>");

        assertThat(fetcher.fetchText(site.url(""))).isEqualTo("Java");
    }

    @Test
    void followsQueryOnlyRedirect() {
        String url = site.redirect("/ilan/detay", "?id=1");

        // Aynı yola döndüğü için sınır dolana kadar hep bu sayfa istenir; yol düşseydi 404 alınırdı.
        assertFails(url, "çok fazla yönlendirme");
    }

    @Test
    void followsUpToThreeRedirectsButNotFour() {
        site.page("/son", "<p>Java</p>");
        site.redirect("/3", "/son");
        site.redirect("/2", "/3");
        String three = site.redirect("/1", "/2");
        String four = site.redirect("/0", "/1");

        assertThat(fetcher.fetchText(three)).isEqualTo("Java");
        assertFails(four, "çok fazla yönlendirme");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"file:///etc/passwd", "http://bozuk adres/"})
    void rejectsInvalidRedirectTarget(String location) {
        assertFails(site.redirect("/ilan", location), "geçersiz bir adrese yönlendiriyor");
    }

    // --- İç ağ koruması (SSRF) ---

    @Test
    void rejectsLoopbackByDefaultWithoutSendingRequest() {
        String url = site.page("/ilan", "<p>Java</p>");
        JobPostingFetcher secure = new JobPostingFetcher(TIMEOUT, false);

        assertThatThrownBy(() -> secure.fetchText(url)).hasMessageContaining("iç ağ");
        assertThat(site.requestCount()).isZero();
    }

    /**
     * Çözümleyici iç ağ IP'si bildirir ama istek yerel sahte sunucuya gider: denetim bozulursa (ör. mutasyon testinde)
     * test, gerçek bir iç ağ adresine bağlanıp beklemek yerine sahte sunucuya ulaşılmasıyla hemen başarısız olur.
     */
    @ParameterizedTest
    @ValueSource(strings = {"10.0.0.1", "172.16.0.1", "192.168.1.1", "169.254.169.254", "100.64.0.1", "100.127.255.255",
            "0.0.0.0", "0.1.2.3", "224.0.0.1", "240.0.0.1", "255.255.255.255", "fe80::1", "fd00::1", "fc00::1", "::",
            "::ffff:10.0.0.1"})
    void alwaysRejectsInternalAddresses(String ip) {
        JobPostingFetcher secure = new JobPostingFetcher(TIMEOUT, false,
                host -> new InetAddress[] {InetAddress.getByName(ip)});
        String url = site.page("/ilan", "<p>Java</p>");

        assertThatThrownBy(() -> secure.fetchText(url)).hasMessageContaining("iç ağ");
        assertThat(site.requestCount()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"10.0.0.1", "[fd00::1]", "[::ffff:10.0.0.1]"})
    void rejectsInternalAddressWrittenInLink(String host) {
        assertFails("http://" + host + "/", "iç ağ");
    }

    @Test
    void rejectsRedirectToInternalAddress() {
        assertFails(site.redirect("/ilan", "http://169.254.169.254/latest/meta-data/"), "iç ağ");
    }

    @Test
    void rejectsHostWhenAnyOfItsAddressesIsInternal() {
        JobPostingFetcher secure = new JobPostingFetcher(TIMEOUT, false, host -> new InetAddress[] {
                InetAddress.getByName("93.184.216.34"), InetAddress.getByName("10.0.0.1")});

        assertThatThrownBy(() -> secure.fetchText("https://ilan.example/1")).hasMessageContaining("iç ağ");
    }

    @ParameterizedTest
    @ValueSource(strings = {"93.184.216.34", "100.63.255.255", "100.128.0.1", "2606:2800:220:1::1"})
    void allowsPublicAddresses(String ip) {
        // Çözümleyici genel bir IP bildirir; denetim geçerse istek yine yerel sahte sunucuya gider.
        JobPostingFetcher secure = new JobPostingFetcher(TIMEOUT, false,
                host -> new InetAddress[] {InetAddress.getByName(ip)});
        String url = site.page("/ilan", "<p>Java</p>");

        assertThat(secure.fetchText(url)).isEqualTo("Java");
    }

    private void assertTimesOut(String url) {
        JobPostingFetcher impatient = new JobPostingFetcher(Duration.ofMillis(500), true);

        assertThatThrownBy(() -> impatient.fetchText(url))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("zamanında yanıt vermedi");
    }

    /** Hata mesajı beklenen parçaları ve metin yapıştırma önerisini içermeli. */
    private void assertFails(String url, String... messageParts) {
        assertThatThrownBy(() -> fetcher.fetchText(url))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContainingAll(messageParts)
                .hasMessageContaining("yapıştırmayı deneyin");
    }

    private static byte[] htmlOfSize(int size) {
        String start = "<p>Java</p><!--";
        String end = "-->";
        return (start + "x".repeat(size - start.length() - end.length()) + end).getBytes(StandardCharsets.US_ASCII);
    }
}
