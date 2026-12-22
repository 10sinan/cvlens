package com.cvlens.service;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.UncheckedIOException;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.select.NodeVisitor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * İş ilanı linkindeki sayfayı indirip okunabilir metnini Jsoup ile çıkarır.
 *
 * <p>Adresi kullanıcı verdiği için sunucunun iç ağa istek atmaya zorlanması (SSRF) engellenir:
 * yalnızca http/https kabul edilir ve alan adının çözüldüğü tüm IP'ler, her yönlendirmede yeniden
 * denetlenir. Çekilemeyen her durum, kullanıcıya gösterilecek Türkçe bir mesajla
 * {@link IllegalArgumentException} olarak bildirilir.
 */
@Service
public class JobPostingFetcher {

    static final int MAX_BODY_BYTES = 2 * 1024 * 1024;
    static final int MAX_REDIRECTS = 3;
    private static final int MAX_PORT = 65_535;

    private static final String USER_AGENT = "Mozilla/5.0 (compatible; JobPostingFetcher/1.0)";
    private static final String PASTE_HINT = " İlan metnini kopyalayıp yapıştırmayı deneyin.";

    private static final String INVALID_LINK =
            "İlan linki geçersiz. Link http:// veya https:// ile başlayan tam bir adres olmalı.";

    /** İlan içeriği olmayan bölümler; kalırlarsa menü metinleri "eksik anahtar kelime" sayılırdı. */
    private static final String NOISE = "script, style, noscript, template, svg, nav, footer, aside, select, button";

    private final Duration timeout;
    private final boolean allowLoopback;
    private final HostResolver hostResolver;

    /** Alan adını IP adreslerine çevirir; testlerde gerçek DNS'e çıkmamak için değiştirilebilir. */
    @FunctionalInterface
    interface HostResolver {
        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    @Autowired
    public JobPostingFetcher(@Value("${cvlens.job-fetch.timeout}") Duration timeout,
                             @Value("${cvlens.job-fetch.allow-loopback}") boolean allowLoopback) {
        this(timeout, allowLoopback, InetAddress::getAllByName);
    }

    JobPostingFetcher(Duration timeout, boolean allowLoopback, HostResolver hostResolver) {
        this.timeout = timeout;
        this.allowLoopback = allowLoopback;
        this.hostResolver = hostResolver;
    }

    /**
     * @throws IllegalArgumentException link geçersizse, izin verilmeyen bir adrese gidiyorsa,
     *                                  sayfa indirilemiyorsa veya içinde metin yoksa
     */
    public String fetchText(String url) {
        try {
            String text = readableText(downloadWithinTimeout(parse(url)));
            if (text.isEmpty()) {
                throw failure("Sayfada okunabilir ilan metni bulunamadı (içerik giriş istiyor veya sonradan yükleniyor olabilir).");
            }
            return text;
        } catch (UncheckedIOException e) {
            throw connectionFailure(e.getCause());
        } catch (IOException e) {
            throw connectionFailure(e);
        }
    }

    /**
     * Süre sınırını tüm indirmeye (DNS, yönlendirmeler, gövde) dışarıdan uygular. Jsoup'un kendi zaman aşımı
     * yetmez: başlıkları gönderip gövdeyi yarım bırakan bir site okumayı süresiz bekletebilir.
     */
    private Document downloadWithinTimeout(URI start) throws IOException {
        FutureTask<Document> download = new FutureTask<>(() -> download(start));
        Thread.startVirtualThread(download);
        try {
            return download.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            throw new SocketTimeoutException("Toplam süre doldu");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new InterruptedIOException("İndirme kesildi");
        } catch (ExecutionException e) {
            switch (e.getCause()) {
                case IOException cause -> throw cause;
                case RuntimeException cause -> throw cause;
                default -> throw new IllegalStateException(e.getCause());
            }
        } finally {
            // Bitmişse etkisizdir; bitmemişse okumada bekleyen iş parçacığını keser.
            download.cancel(true);
        }
    }

    private Document download(URI start) throws IOException {
        // Oturum, yönlendirmeler arasında çerezleri taşır; bazı siteler çerez olmadan sürekli yönlendirir.
        Connection session = Jsoup.newSession()
                .userAgent(USER_AGENT)
                .timeout((int) timeout.toMillis())
                .header("Accept-Language", "tr,en;q=0.8")
                .followRedirects(false)
                .ignoreHttpErrors(true)
                .ignoreContentType(true)
                // Jsoup sınırda sessizce keser; aşımı fark edebilmek için bir bayt fazlası istenir.
                .maxBodySize(MAX_BODY_BYTES + 1);

        URI current = start;
        for (int redirects = 0; redirects <= MAX_REDIRECTS; redirects++) {
            requireAllowedAddress(current);
            Connection.Response response = execute(session.newRequest(current.toURL()));
            if (!isRedirect(response.statusCode())) {
                return readHtml(response);
            }
            current = redirectTarget(current, response.header("Location"));
        }
        throw failure("Link çok fazla yönlendirme yapıyor.");
    }

    private static Connection.Response execute(Connection request) throws IOException {
        try {
            return request.execute();
        } catch (IllegalArgumentException e) {
            // Kütüphanenin İngilizce mesajı kullanıcıya gösterilmesin.
            throw new IOException(e);
        }
    }

    private static Document readHtml(Connection.Response response) throws IOException {
        requireSuccess(response.statusCode());
        String contentType = response.contentType() == null ? "" : response.contentType().toLowerCase(Locale.ROOT);
        if (!contentType.startsWith("text/html") && !contentType.startsWith("application/xhtml+xml")) {
            throw failure("Link bir web sayfasına gitmiyor.");
        }
        if (response.bodyAsBytes().length > MAX_BODY_BYTES) {
            throw failure("Sayfa çok büyük (en fazla 2MB).");
        }
        return response.parse();
    }

    private static void requireSuccess(int status) {
        if (status >= 200 && status < 300) {
            return;
        }
        throw switch (status) {
            // 999: LinkedIn'in otomatik erişimi reddederken kullandığı standart dışı kod.
            case 401, 403, 429, 999 -> failure("Site, ilanın otomatik okunmasına izin vermiyor (HTTP " + status + ").");
            case 404, 410 -> failure("İlan sayfası bulunamadı; ilan kaldırılmış olabilir (HTTP " + status + ").");
            default -> failure("İlan sitesi hata döndürdü (HTTP " + status + ").");
        };
    }

    private static boolean isRedirect(int status) {
        return switch (status) {
            case 301, 302, 303, 307, 308 -> true;
            default -> false;
        };
    }

    private static URI redirectTarget(URI current, String location) {
        if (location == null || location.isBlank()) {
            throw failure("Link geçersiz bir adrese yönlendiriyor.");
        }
        String target = location.strip();
        if (target.startsWith("?")) {
            // URI.resolve, sadece sorgudan oluşan adreslerde yolun son parçasını düşürür.
            target = current.getRawPath() + target;
        }
        try {
            return requireWebAddress(current.resolve(target));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Link geçersiz bir adrese yönlendiriyor." + PASTE_HINT, e);
        }
    }

    private static URI parse(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("İlan linki boş olamaz.");
        }
        try {
            return requireWebAddress(new URI(url.strip()));
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(INVALID_LINK, e);
        }
    }

    private static URI requireWebAddress(URI uri) {
        boolean web = "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());
        if (!web || uri.getHost() == null || uri.getPort() > MAX_PORT) {
            throw new IllegalArgumentException(INVALID_LINK);
        }
        return uri;
    }

    private void requireAllowedAddress(URI uri) throws UnknownHostException {
        for (InetAddress address : hostResolver.resolve(uri.getHost())) {
            boolean allowed = address.isLoopbackAddress() ? allowLoopback : !isInternal(address);
            if (!allowed) {
                throw failure("Güvenlik nedeniyle yerel veya iç ağ adreslerine erişilemez.");
            }
        }
    }

    private static boolean isInternal(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLinkLocalAddress() || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = address.getAddress();
        int first = bytes[0] & 0xFF;
        int second = bytes[1] & 0xFF;
        return switch (address) {
            // 0.0.0.0/8, 100.64.0.0/10 (operatör içi NAT) ve 240.0.0.0/4 (ayrılmış)
            case Inet4Address v4 -> first == 0 || (first == 100 && (second & 0xC0) == 64) || first >= 240;
            // fc00::/7 (IPv6 özel ağ)
            case Inet6Address v6 -> (first & 0xFE) == 0xFC;
            default -> true;
        };
    }

    private static String readableText(Document page) {
        page.select(NOISE).remove();
        StringBuilder raw = new StringBuilder();
        contentRoot(page).traverse(new NodeVisitor() {
            @Override
            public void head(Node node, int depth) {
                if (node instanceof TextNode text) {
                    raw.append(text.getWholeText().replaceAll("[\\s\\u00A0]+", " "));
                } else {
                    breakLine(node);
                }
            }

            @Override
            public void tail(Node node, int depth) {
                breakLine(node);
            }

            /** Blok öğeler ayrı satıra yazılır; yoksa "Java" ve "Spring" hücreleri "JavaSpring" olurdu. */
            private void breakLine(Node node) {
                if (node instanceof Element element && (element.isBlock() || element.nameIs("br"))) {
                    raw.append('\n');
                }
            }
        });
        return raw.toString().lines()
                .map(line -> line.replaceAll(" +", " ").strip())
                .filter(line -> !line.isEmpty())
                .collect(Collectors.joining("\n"));
    }

    /** Varsa sayfanın ana içeriği; birden çok article varsa (ör. benzer ilanlar) tüm gövde kullanılır. */
    private static Element contentRoot(Document page) {
        for (String selector : List.of("main, [role=main]", "article")) {
            List<Element> candidates = page.select(selector).stream().filter(Element::hasText).toList();
            if (candidates.size() == 1) {
                return candidates.getFirst();
            }
        }
        return page.body();
    }

    private static IllegalArgumentException connectionFailure(IOException cause) {
        String message = switch (cause) {
            // InterruptedIOException, SocketTimeoutException'ı da kapsar.
            case InterruptedIOException e -> "İlan sayfası zamanında yanıt vermedi.";
            case HttpTimeoutException e -> "İlan sayfası zamanında yanıt vermedi.";
            case UnknownHostException e -> "Linkteki site bulunamadı. Adresi kontrol edin.";
            default -> "İlan sayfasına bağlanılamadı.";
        };
        return new IllegalArgumentException(message + PASTE_HINT, cause);
    }

    private static IllegalArgumentException failure(String message) {
        return new IllegalArgumentException(message + PASTE_HINT);
    }
}
