package university.innopolis.reviews;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import university.innopolis.reviews.adapters.inbound.JsonCodec;
import university.innopolis.reviews.adapters.inbound.ReviewServer;
import university.innopolis.reviews.adapters.outbound.Counters;
import university.innopolis.reviews.adapters.outbound.DictionaryModel;
import university.innopolis.reviews.adapters.outbound.JsonlFileSink;
import university.innopolis.reviews.adapters.outbound.SafeAuditLog;
import university.innopolis.reviews.application.ClassifyReview;
import university.innopolis.reviews.domain.Ports;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import static org.junit.jupiter.api.Assertions.*;

class HttpIntegrationTest {
    @TempDir Path directory;
    private ReviewServer server;
    private final ObjectMapper json = JsonCodec.createMapper();
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final AtomicBoolean failStore = new AtomicBoolean();
    private final AtomicBoolean failQueue = new AtomicBoolean();
    private final AtomicBoolean failModel = new AtomicBoolean();
    private final StringBuffer logs = new StringBuffer();
    private Path results, queue;

    @BeforeEach void start() throws Exception {
        results = directory.resolve("results.jsonl");
        queue = directory.resolve("queue.jsonl");
        var storeSink = new JsonlFileSink(results, json);
        var queueSink = new JsonlFileSink(queue, json);
        Ports.ResultStore store = r -> {
            if (failStore.get()) throw new IllegalStateException("secret-storage-path");
            storeSink.save(r);
        };
        Ports.CriticalReviewQueue output = r -> {
            if (failQueue.get()) throw new IllegalStateException("secret-queue-path");
            queueSink.enqueue(r);
        };
        Logger logger = Logger.getLogger("test-" + UUID.randomUUID());
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            public void publish(LogRecord record) { logs.append(record.getMessage()).append('\n'); }
            public void flush() {}
            public void close() {}
        });
        var audit = new SafeAuditLog(logger);
        var counters = new Counters();
        var model = new DictionaryModel(Map.of("отличный", 2.0, "брак", -3.0), 0);
        Ports.Model modelPort = text -> {
            if (failModel.get()) throw new IllegalStateException("private-model-path");
            return model.predict(text);
        };
        var useCase = new ClassifyReview(modelPort, store, output, audit, counters);
        server = new ReviewServer(new ReviewServer.Settings("127.0.0.1", 0, 4, 100, 5000, 65536),
                json, useCase, audit, counters);
        server.start();
    }

    @AfterEach void stop() { if (server != null) server.close(); }

    private HttpRequest request(String path, String method, String body, String type) {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + path))
                .timeout(Duration.ofSeconds(10));
        if (type != null) builder.header("Content-Type", type);
        return builder.method(method, HttpRequest.BodyPublishers.ofString(body)).build();
    }
    private HttpResponse<String> send(String body) throws Exception {
        return client.send(request(ReviewServer.CLASSIFY_PATH, "POST", body, "application/json"),
                HttpResponse.BodyHandlers.ofString());
    }
    private String body(String id, String text, int rating) throws Exception {
        return json.writeValueAsString(Map.of("reviewId", id, "text", text, "rating", rating));
    }

    @Test void criticalRequestPersistsMetadataBeforeSuccessWithoutCopyingText() throws Exception {
        String text = "Брак. СекретноеИмя, +7-999-123-45-67";
        var response = send(body("r1", text, 1));
        assertEquals(200, response.statusCode());
        JsonNode node = json.readTree(response.body());
        assertTrue(node.get("critical").booleanValue());
        assertEquals("queued", node.get("routingStatus").textValue());
        assertEquals("negative", node.get("sentiment").textValue());
        String id = node.get("requestId").textValue();
        assertEquals(id, response.headers().firstValue("X-Request-Id").orElseThrow());
        UUID.fromString(id);
        assertEquals(1, Files.readAllLines(results).size());
        assertEquals(1, Files.readAllLines(queue).size());
        assertEquals(id, json.readTree(Files.readString(queue)).get("requestId").textValue());
        String saved = Files.readString(results) + Files.readString(queue) + logs;
        assertFalse(saved.contains("СекретноеИмя"));
        assertFalse(saved.contains("+7-999-123-45-67"));
        assertFalse(logs.toString().contains("r1"));
        assertTrue(logs.toString().contains(id));
    }

    @Test void ordinaryReviewDoesNotCreateCriticalEvent() throws Exception {
        var response = send(body("r2", "Отличный!", 5));
        assertEquals(200, response.statusCode());
        var node = json.readTree(response.body());
        assertEquals("positive", node.get("sentiment").textValue());
        assertFalse(node.get("critical").booleanValue());
        assertEquals("not_required", node.get("routingStatus").textValue());
        assertEquals("", Files.readString(queue));
    }

    @ParameterizedTest
    @ValueSource(strings={"", "null", "[]", "{}", "{", "{} {}",
        "{\"reviewId\":\"id\",\"text\":\"x\",\"rating\":0}",
        "{\"reviewId\":\"id\",\"text\":\"x\",\"rating\":6}",
        "{\"reviewId\":\"id\",\"text\":\"x\",\"rating\":2.5}",
        "{\"reviewId\":\"id\",\"text\":\"x\",\"rating\":\"2\"}",
        "{\"reviewId\":9,\"text\":\"x\",\"rating\":2}",
        "{\"reviewId\":\"id\",\"text\":null,\"rating\":2}",
        "{\"reviewId\":\"id\",\"text\":\" \",\"rating\":2}",
        "{\"reviewId\":\"id\",\"text\":\"x\",\"rating\":2,\"extra\":true}",
        "{\"reviewId\":\"id\",\"text\":\"x\",\"rating\":2,\"rating\":5}",
        "{\"text\":\"x\",\"rating\":2}",
        "{\"reviewId\":\"id\",\"rating\":2}",
        "{\"reviewId\":\"id\",\"text\":\"x\"}",
        "{\"reviewId\":null,\"text\":\"x\",\"rating\":2}",
        "{\"reviewId\":\"id\",\"text\":\"x\",\"rating\":null}",
        "{\"reviewId\":\"id\",\"text\":5,\"rating\":2}",
        "{\"reviewId\":\"id\",\"text\":\"x\",\"rating\":true}",
        "{\"reviewId\":\"id\",\"text\":\"x\",\"rating\":2.0}",
        "{\"reviewId\":\"id\",\"text\":\"x\",\"rating\":2147483648}",
        "{\"reviewId\":\" \",\"text\":\"x\",\"rating\":2}"})
    void invalidRequestsDoNotWriteData(String body) throws Exception {
        var response = send(body);
        assertEquals(400, response.statusCode());
        assertEquals("BAD_REQUEST", json.readTree(response.body()).get("code").textValue());
        assertEquals("", Files.readString(results));
        assertEquals("", Files.readString(queue));
    }

    @Test void exactFieldLimitsAndOverLimitAreHandled() throws Exception {
        assertEquals(200, send(body("x".repeat(100), "a".repeat(5000), 5)).statusCode());
        assertEquals(400, send(body("x".repeat(101), "a", 5)).statusCode());
        assertEquals(400, send(body("id", "a".repeat(5001), 5)).statusCode());
        assertEquals(1, Files.readAllLines(results).size());
    }

    @Test void validJsonWithCharsetIsTrimmedBeforeBusinessLogic() throws Exception {
        var response = client.send(request(ReviewServer.CLASSIFY_PATH, "POST",
                body("  trimmed-id  ", "  ОТЛИЧНЫЙ!  ", 2), "Application/JSON; charset=utf-8"),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        var result = json.readTree(response.body());
        assertEquals("trimmed-id", result.get("reviewId").textValue());
        assertEquals("positive", result.get("sentiment").textValue());
        assertTrue(result.get("critical").booleanValue());
    }

    @Test void modelFailureReturnsSafe500WithoutWritingAndThenRecovers() throws Exception {
        failModel.set(true);
        var response = send(body("model-failure", "Брак", 1));
        assertEquals(500, response.statusCode());
        assertFalse(response.body().contains("private-model-path"));
        assertEquals("", Files.readString(results));
        assertEquals("", Files.readString(queue));
        failModel.set(false);
        assertEquals(200, send(body("model-recovered", "Отличный", 5)).statusCode());
    }

    @ParameterizedTest
    @ValueSource(strings={"/health", "/metrics"})
    void monitoringEndpointsRejectPost(String path) throws Exception {
        var response = client.send(request(path, "POST", "{}", "application/json"), HttpResponse.BodyHandlers.ofString());
        assertEquals(405, response.statusCode());
        assertEquals("GET", response.headers().firstValue("Allow").orElseThrow());
        assertEquals("METHOD_NOT_ALLOWED", json.readTree(response.body()).get("code").textValue());
    }

    @Test void storageFailureReturnsSafe500ThenServerRecovers() throws Exception {
        failStore.set(true);
        var failed = send(body("id", "СекретноеИмя", 1));
        assertEquals(500, failed.statusCode());
        assertEquals("INTERNAL_ERROR", json.readTree(failed.body()).get("code").textValue());
        assertFalse(failed.body().contains("secret-storage-path"));
        assertFalse(logs.toString().contains("СекретноеИмя"));
        assertEquals("", Files.readString(queue));
        failStore.set(false);
        assertEquals(200, send(body("id", "text", 5)).statusCode());
    }

    @Test void queueFailureReturns500AndLeavesExplicitPartialResult() throws Exception {
        failQueue.set(true);
        var response = send(body("id", "Брак", 1));
        assertEquals(500, response.statusCode());
        assertFalse(response.body().contains("queued"));
        assertEquals(1, Files.readAllLines(results).size());
        assertEquals("", Files.readString(queue));
    }

    @Test void protocolErrorsAreDistinct() throws Exception {
        var unknown = client.send(request("/unknown", "GET", "", null), HttpResponse.BodyHandlers.ofString());
        assertEquals(404, unknown.statusCode());
        var method = client.send(request(ReviewServer.CLASSIFY_PATH, "GET", "", null), HttpResponse.BodyHandlers.ofString());
        assertEquals(405, method.statusCode());
        assertEquals("POST", method.headers().firstValue("Allow").orElseThrow());
        var type = client.send(request(ReviewServer.CLASSIFY_PATH, "POST", "{}", "text/plain"), HttpResponse.BodyHandlers.ofString());
        assertEquals(415, type.statusCode());
        assertEquals(413, send(" ".repeat(65537)).statusCode());
        assertEquals(200, send(body("id", "x", 5)).statusCode());
    }

    @Test void parallelRequestsKeepEveryRecordWholeAndUnique() throws Exception {
        var futures = new ArrayList<java.util.concurrent.CompletableFuture<HttpResponse<String>>>();
        for (int i=0;i<100;i++) {
            futures.add(client.sendAsync(request(ReviewServer.CLASSIFY_PATH, "POST",
                    body("review-" + i, "Отличный", i%2==0 ? 1 : 5), "application/json"), HttpResponse.BodyHandlers.ofString()));
        }
        for (var future:futures) assertEquals(200, future.join().statusCode());
        var lines = Files.readAllLines(results);
        assertEquals(100, lines.size());
        var ids = new HashSet<String>();
        var requestIds = new HashSet<String>();
        for (String line:lines) {
            var node = json.readTree(line);
            ids.add(node.get("reviewId").textValue());
            requestIds.add(node.get("requestId").textValue());
        }
        assertEquals(100, ids.size());
        assertEquals(100, requestIds.size());
        var events = Files.readAllLines(queue);
        assertEquals(50, events.size());
        for (String line:events) assertTrue(json.readTree(line).get("critical").booleanValue());
    }

    @Test void healthAndMetricsReportProcessing() throws Exception {
        assertEquals(200, client.send(request("/health", "GET", "", null), HttpResponse.BodyHandlers.ofString()).statusCode());
        send(body("first", "text", 5));
        failStore.set(true);
        send(body("second", "text", 5));
        var response = client.send(request("/metrics", "GET", "", null), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("review_processing_total 2\n"));
        assertTrue(response.body().contains("review_processing_errors_total 1\n"));
    }
}
