package university.innopolis.reviews;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class StartupIntegrationTest {
    @TempDir Path directory;

    private void assertStartupFails(Map<String, String> overrides) throws Exception {
        Path config = Path.of("config/application.properties").toAbsolutePath();
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        ProcessBuilder builder = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", classpath, "university.innopolis.reviews.infrastructure.Main");
        builder.redirectErrorStream(true);
        Map<String, String> environment = builder.environment();
        environment.putAll(Map.of(
                "APP_CONFIG", config.toString(), "APP_PORT", "0", "APP_HOST", "127.0.0.1",
                "MODEL_PATH", Path.of("config/demo-model.properties").toAbsolutePath().toString(),
                "RESULTS_PATH", directory.resolve("results.jsonl").toString(),
                "QUEUE_PATH", directory.resolve("queue.jsonl").toString(),
                "LOG_PATH", directory.resolve("service.log").toString()));
        environment.putAll(overrides);
        Process process = builder.start();
        try {
            assertTrue(process.waitFor(10, TimeUnit.SECONDS), "Startup failure must terminate promptly");
            assertEquals(1, process.exitValue());
            String diagnostic = new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(diagnostic.contains("STARTUP_FAILED"));
            assertFalse(diagnostic.contains(directory.toString()), "Startup diagnostics must not disclose paths");
        } finally {
            process.destroyForcibly();
        }
    }

    @Test void missingModelStopsStartup() throws Exception {
        assertStartupFails(Map.of("MODEL_PATH", directory.resolve("missing.properties").toString()));
    }

    @Test void collidingStoragePathsStopStartup() throws Exception {
        assertStartupFails(Map.of("QUEUE_PATH", directory.resolve("results.jsonl").toString()));
    }

    @Test void directoryInsteadOfOutputFileStopsStartup() throws Exception {
        Path invalidOutput = directory.resolve("not-a-file");
        Files.createDirectory(invalidOutput);
        assertStartupFails(Map.of("RESULTS_PATH", invalidOutput.toString()));
    }
}
