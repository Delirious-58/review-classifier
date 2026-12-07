package university.innopolis.reviews.adapters.inbound;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import university.innopolis.reviews.application.ClassifyReview;
import university.innopolis.reviews.adapters.outbound.Counters;
import university.innopolis.reviews.domain.Ports;
import university.innopolis.reviews.domain.Review;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ReviewServer implements AutoCloseable {
    public static final String CLASSIFY_PATH = "/api/v1/reviews/classify";
    public record Settings(String host, int port, int threads, int maxId, int maxText, int maxBody) {}
    private final HttpServer server;
    private final ExecutorService executor;
    private final Settings settings;
    private final ObjectMapper json;
    private final ClassifyReview useCase;
    private final Ports.Audit audit;
    private final Counters counters;

    public ReviewServer(Settings settings, ObjectMapper json, ClassifyReview useCase,
                        Ports.Audit audit, Counters counters) throws IOException {
        this.settings = settings;
        this.json = json;
        this.useCase = useCase;
        this.audit = audit;
        this.counters = counters;
        server = HttpServer.create(new InetSocketAddress(settings.host(), settings.port()), 0);
        executor = Executors.newFixedThreadPool(settings.threads());
        server.setExecutor(executor);
        server.createContext("/", this::handle);
    }

    public void start() { server.start(); }
    public int port() { return server.getAddress().getPort(); }

    private void handle(HttpExchange exchange) throws IOException {
        String requestId = UUID.randomUUID().toString();
        exchange.getResponseHeaders().set("X-Request-Id", requestId);
        try {
            String path = exchange.getRequestURI().getPath();
            if ("/health".equals(path) || "/metrics".equals(path)) {
                if (!"GET".equals(exchange.getRequestMethod())) {
                    rejectMethod(exchange, requestId, "GET");
                } else if ("/health".equals(path)) {
                    sendJson(exchange, 200, Map.of("status", "ok"));
                } else {
                    sendBytes(exchange, 200, "text/plain; version=0.0.4; charset=utf-8",
                            counters.prometheus().getBytes(StandardCharsets.UTF_8));
                }
                return;
            }
            if (!CLASSIFY_PATH.equals(path)) {
                reject(exchange, 404, "NOT_FOUND", "Ресурс не найден", requestId);
                return;
            }
            if (!"POST".equals(exchange.getRequestMethod())) {
                rejectMethod(exchange, requestId, "POST");
                return;
            }
            String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
            if (contentType == null || !contentType.split(";", 2)[0].trim()
                    .toLowerCase(Locale.ROOT).equals("application/json")) {
                reject(exchange, 415, "UNSUPPORTED_MEDIA_TYPE", "Ожидается application/json", requestId);
                return;
            }
            byte[] body;
            try (var input = exchange.getRequestBody()) {
                body = input.readNBytes(settings.maxBody() + 1);
            }
            if (body.length > settings.maxBody()) {
                reject(exchange, 413, "PAYLOAD_TOO_LARGE", "Слишком большое тело запроса", requestId);
                return;
            }
            Review review;
            try {
                review = JsonCodec.parseReview(json, body, settings.maxId(), settings.maxText());
            } catch (IOException | IllegalArgumentException e) {
                reject(exchange, 400, "BAD_REQUEST", "Некорректный запрос", requestId);
                return;
            }
            var result = useCase.execute(review, requestId);
            sendJson(exchange, 200, Map.of("reviewId", result.reviewId(), "sentiment", result.sentiment(),
                    "critical", result.critical(), "routingStatus", result.critical() ? "queued" : "not_required",
                    "requestId", requestId));
        } catch (RuntimeException e) {
            // Never copy exception messages, paths or review text to the response/log.
            sendJson(exchange, 500, error("INTERNAL_ERROR", "Внутренняя ошибка сервиса", requestId));
        } finally {
            exchange.close();
        }
    }

    private void rejectMethod(HttpExchange exchange, String requestId, String allowed) throws IOException {
        exchange.getResponseHeaders().set("Allow", allowed);
        reject(exchange, 405, "METHOD_NOT_ALLOWED", "Метод не поддерживается", requestId);
    }
    private void reject(HttpExchange exchange, int status, String code, String message, String id) throws IOException {
        audit.record(id, "HTTP_REJECTED", 0);
        sendJson(exchange, status, error(code, message, id));
    }
    private static Map<String, String> error(String code, String message, String id) {
        return Map.of("code", code, "message", message, "requestId", id);
    }
    private void sendJson(HttpExchange exchange, int status, Object value) throws IOException {
        sendBytes(exchange, status, "application/json; charset=utf-8", json.writeValueAsBytes(value));
    }
    private static void sendBytes(HttpExchange exchange, int status, String contentType, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, body.length);
        try (var output = exchange.getResponseBody()) { output.write(body); }
    }
    @Override public void close() {
        server.stop(0);
        executor.shutdownNow();
    }
}
