package com.cvlens.support;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * İlan sitelerini taklit eden, testin içinde çalışan küçük HTTP sunucusu.
 * Böylece link testleri gerçek internete çıkmaz ve her durumu (403, yavaş yanıt vb.) üretebilir.
 */
public class FakeJobSite implements AutoCloseable {

    private final HttpServer server;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final AtomicInteger requestCount = new AtomicInteger();

    public FakeJobSite() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        server.setExecutor(executor);
        server.start();
    }

    /** Verilen gövdeyi UTF-8 HTML sayfası olarak yayınlar ve adresini döner. */
    public String page(String path, String bodyHtml) {
        String html = "<!DOCTYPE html><html><head><title>Sekme başlığı</title></head><body>" + bodyHtml + "</body></html>";
        return respond(path, 200, "text/html; charset=UTF-8", html.getBytes(StandardCharsets.UTF_8));
    }

    /** Verilen durum kodu, içerik türü (null: başlık gönderilmez) ve gövdeyle yanıt verir. */
    public String respond(String path, int status, String contentType, byte[] body) {
        return handle(path, exchange -> {
            if (contentType != null) {
                exchange.getResponseHeaders().set("Content-Type", contentType);
            }
            send(exchange, status, body);
        });
    }

    /** Yönlendirme yanıtı verir; location null ise Location başlığı gönderilmez. */
    public String redirect(String path, String location) {
        return handle(path, exchange -> {
            if (location != null) {
                exchange.getResponseHeaders().set("Location", location);
            }
            send(exchange, 302, new byte[0]);
        });
    }

    /** Başlıkları hemen gönderir ama gövdeyi süre dolana kadar tamamlamaz. */
    public String stalledBody(String path, long millis) {
        return handle(path, exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, 0);
            OutputStream out = exchange.getResponseBody();
            out.write("<p>Java".getBytes(StandardCharsets.UTF_8));
            out.flush();
            sleep(millis);
        });
    }

    /** Hiç yanıt vermeden bekler. */
    public String slow(String path, long millis) {
        return handle(path, exchange -> {
            sleep(millis);
            send(exchange, 200, new byte[0]);
        });
    }

    public String url(String path) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + path;
    }

    public int requestCount() {
        return requestCount.get();
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }

    private interface Handler {
        void handle(HttpExchange exchange) throws IOException;
    }

    private String handle(String path, Handler handler) {
        server.createContext(path, exchange -> {
            requestCount.incrementAndGet();
            try (exchange) {
                handler.handle(exchange);
            }
        });
        return url(path);
    }

    private static void send(HttpExchange exchange, int status, byte[] body) throws IOException {
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        if (body.length > 0) {
            exchange.getResponseBody().write(body);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
