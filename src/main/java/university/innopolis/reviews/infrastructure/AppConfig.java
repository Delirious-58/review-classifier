package university.innopolis.reviews.infrastructure;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

public record AppConfig(String host, int port, int threads, int maxId, int maxText, int maxBody,
                        Path model, double threshold, Path results, Path queue, Path log) {
    public static AppConfig load(Path file, Map<String, String> environment) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { properties.load(reader); }
        String host = value(properties, environment, "host", "APP_HOST");
        int port = integer(properties, environment, "port", "APP_PORT", 0, 65535);
        int threads = integer(properties, environment, "threads", "APP_THREADS", 1, 256);
        int maxId = integer(properties, environment, "max.id", "MAX_ID_LENGTH", 1, 10000);
        int maxText = integer(properties, environment, "max.text", "MAX_TEXT_LENGTH", 1, 1000000);
        int maxBody = integer(properties, environment, "max.body", "MAX_BODY_BYTES", 1, 16777216);
        double threshold = Double.parseDouble(value(properties, environment, "threshold", "MODEL_THRESHOLD"));
        if (!Double.isFinite(threshold)) throw new IllegalArgumentException("Invalid threshold");
        Path model = path(properties, environment, "model", "MODEL_PATH");
        Path results = path(properties, environment, "results", "RESULTS_PATH");
        Path queue = path(properties, environment, "queue", "QUEUE_PATH");
        Path log = path(properties, environment, "log", "LOG_PATH");
        Set<Path> distinct = new HashSet<>(Set.of(model));
        for (Path output : new Path[]{results, queue, log}) {
            if (!distinct.add(output)) throw new IllegalArgumentException("Paths must be distinct");
        }
        return new AppConfig(host, port, threads, maxId, maxText, maxBody, model, threshold, results, queue, log);
    }
    private static String value(Properties p, Map<String,String> env, String key, String envKey) {
        String result = env.containsKey(envKey) ? env.get(envKey) : p.getProperty(key);
        if (result == null || result.isBlank()) throw new IllegalArgumentException("Missing configuration: " + key);
        return result.trim();
    }
    private static int integer(Properties p, Map<String,String> env, String key, String envKey, int min, int max) {
        int result = Integer.parseInt(value(p, env, key, envKey));
        if (result < min || result > max) throw new IllegalArgumentException("Invalid configuration: " + key);
        return result;
    }
    private static Path path(Properties p, Map<String,String> env, String key, String envKey) {
        return Path.of(value(p, env, key, envKey)).toAbsolutePath().normalize();
    }
}
