package university.innopolis.reviews;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import university.innopolis.reviews.infrastructure.AppConfig;
import university.innopolis.reviews.adapters.outbound.DictionaryModel;
import university.innopolis.reviews.adapters.outbound.JsonlFileSink;
import university.innopolis.reviews.adapters.outbound.InfrastructureException;
import university.innopolis.reviews.adapters.inbound.JsonCodec;
import university.innopolis.reviews.domain.ClassificationRecord;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ConfigAndArchitectureTest {
    @TempDir Path directory;

    @Test void environmentOverridesConfigurationAndRejectsBadValues() throws Exception {
        Path config = Path.of("config/application.properties");
        var loaded = AppConfig.load(config, Map.of("APP_PORT", "0", "RESULTS_PATH", directory.resolve("res.jsonl").toString()));
        assertEquals(0, loaded.port());
        assertEquals(directory.resolve("res.jsonl"), loaded.results());
        assertThrows(IllegalArgumentException.class, () -> AppConfig.load(config, Map.of("APP_THREADS", "0")));
        assertThrows(IllegalArgumentException.class, () -> AppConfig.load(config, Map.of("APP_PORT", "bad")));
        assertThrows(IllegalArgumentException.class, () -> AppConfig.load(config, Map.of("MODEL_THRESHOLD", "NaN")));
        assertThrows(IllegalArgumentException.class, () -> AppConfig.load(config, Map.of("RESULTS_PATH", "data/service.log")));
    }

    @Test void modelLoadsUtf8AndFailsOnMissingOrInvalidWeights() throws Exception {
        Path model = directory.resolve("model.properties");
        Files.writeString(model, "отличный=2\nбрак=-3\n");
        assertEquals("positive", DictionaryModel.load(model, 0).predict("Отличный!"));
        assertThrows(java.io.IOException.class, () -> DictionaryModel.load(directory.resolve("missing"), 0));
        Files.writeString(model, "word=not-a-number\n");
        assertThrows(NumberFormatException.class, () -> DictionaryModel.load(model, 0));
    }

    @Test void fileAdapterAppendsAndSurfacesWriteFailure() throws Exception {
        Path file = directory.resolve("records.jsonl");
        var sink = new JsonlFileSink(file, JsonCodec.createMapper());
        sink.save(new ClassificationRecord("one", "positive", false, "id1"));
        sink.save(new ClassificationRecord("two", "negative", true, "id2"));
        assertEquals(2, Files.readAllLines(file).size());
        Files.delete(file);
        Files.createDirectory(file);
        assertThrows(InfrastructureException.class,
                () -> sink.save(new ClassificationRecord("three", "negative", true, "id3")));
    }

    @Test void coreDoesNotImportHttpJsonOrFilesystemAdapters() throws Exception {
        Path base = Path.of("src/main/java/university/innopolis/reviews");
        for (String layer : new String[]{"domain", "application"}) {
            try (var sources = Files.walk(base.resolve(layer))) {
                for (Path file : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                    String code = Files.readString(file);
                    assertFalse(code.contains("import com.fasterxml"), file.toString());
                    assertFalse(code.contains("import com.sun.net.httpserver"), file.toString());
                    assertFalse(code.contains("import java.nio.file"), file.toString());
                    assertFalse(code.contains("import java.io"), file.toString());
                    assertFalse(code.contains("import university.innopolis.reviews.adapters"), file.toString());
                }
            }
        }
    }
}
