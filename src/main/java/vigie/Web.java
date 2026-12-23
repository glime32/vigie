package vigie;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/** Serves the page to anyone, and the figures to those who have the key. */
final class Web {

    private static final Map<String, String> PAGE = Map.of("/", "index.html", "/style.css", "style.css", "/page.js", "page.js",
            "/fira-400.woff2", "fira-400.woff2", "/fira-condensed-600.woff2", "fira-condensed-600.woff2");
    private static final Map<String, String> TYPES = Map.of("html", "text/html; charset=utf-8", "css", "text/css; charset=utf-8",
            "js", "text/javascript; charset=utf-8", "woff2", "font/woff2");
    private static final long FRESH = 20_000;

    private final HttpServer http;
    // one for each connection: a visitor who stops halfway through a request does not hold back the others
    private final ExecutorService threads = Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("vigie-web").factory());
    private final Supplier<Future<?>> figures;
    private volatile String key;
    private byte[] answer;
    private long answered;

    Web(int port, String key, Supplier<Future<?>> figures) throws IOException {
        this.key = key;
        this.figures = figures;
        http = HttpServer.create(new InetSocketAddress(port), 16);
        http.createContext("/", this::answer);
        http.setExecutor(threads);
        http.start();
    }

    void key(String key) {
        this.key = key;
    }

    private void answer(HttpExchange x) throws IOException {
        try (x) {
            var headers = x.getResponseHeaders();
            headers.set("X-Content-Type-Options", "nosniff");
            headers.set("Referrer-Policy", "no-referrer");
            headers.set("Content-Security-Policy", "default-src 'self'; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'");
            String path = x.getRequestURI().getPath();
            if (!x.getRequestMethod().equals("GET")) send(x, 405, "text/plain", new byte[0]);
            else if (path.equals("/data")) data(x);
            else if (PAGE.containsKey(path)) {
                String file = PAGE.get(path);
                try (InputStream in = Web.class.getResourceAsStream("/web/" + file)) {
                    headers.set("Cache-Control", "no-cache");
                    send(x, 200, TYPES.get(file.substring(file.lastIndexOf('.') + 1)), in.readAllBytes());
                }
            } else send(x, 404, "text/plain", new byte[0]);
        }
    }

    private void data(HttpExchange x) throws IOException {
        x.getResponseHeaders().set("Cache-Control", "no-store");
        String given = x.getRequestHeaders().getFirst("X-Key");
        if (given == null || !MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8), key.getBytes(StandardCharsets.UTF_8))) {
            send(x, 403, "text/plain", new byte[0]);
            return;
        }
        byte[] json;
        try {
            json = figures();
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            send(x, 503, "text/plain", new byte[0]);
            return;
        }
        send(x, 200, "application/json", json);
    }

    /** Several people looking at once cost one reading. */
    private synchronized byte[] figures() throws InterruptedException, ExecutionException, TimeoutException {
        if (answer == null || System.currentTimeMillis() - answered > FRESH) {
            answer = new Gson().toJson(figures.get().get(10, TimeUnit.SECONDS)).getBytes(StandardCharsets.UTF_8);
            answered = System.currentTimeMillis();
        }
        return answer;
    }

    private static void send(HttpExchange x, int code, String type, byte[] body) throws IOException {
        x.getResponseHeaders().set("Content-Type", type);
        x.sendResponseHeaders(code, body.length == 0 ? -1 : body.length);
        if (body.length > 0) x.getResponseBody().write(body);
    }

    void stop() {
        http.stop(0);
        threads.shutdownNow();
    }
}
