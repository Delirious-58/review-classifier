package university.innopolis.reviews.adapters.outbound;

import com.fasterxml.jackson.databind.ObjectMapper;
import university.innopolis.reviews.domain.ClassificationRecord;
import university.innopolis.reviews.domain.Ports;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** One instance per file, one API process per output directory. */
public final class JsonlFileSink implements Ports.ResultStore, Ports.CriticalReviewQueue {
    private final Path path;
    private final ObjectMapper json;

    public JsonlFileSink(Path path, ObjectMapper json) throws IOException {
        this.path = path.toAbsolutePath().normalize();
        this.json = json;
        Files.createDirectories(this.path.getParent());
        try (var ignored = Files.newBufferedWriter(this.path, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND)) { /* Fail fast on unwritable path. */ }
    }

    private synchronized void append(ClassificationRecord record) {
        try (var writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            writer.write(json.writeValueAsString(record));
            writer.newLine();
        } catch (IOException e) {
            throw new InfrastructureException("Storage operation failed", e);
        }
    }

    @Override public void save(ClassificationRecord record) { append(record); }
    @Override public void enqueue(ClassificationRecord record) { append(record); }
}
