package university.innopolis.reviews.adapters.outbound;

import university.innopolis.reviews.domain.Ports;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Demonstration model; never presented as the missing original model. */
public final class DictionaryModel implements Ports.Model {
    private static final Pattern WORD = Pattern.compile("\\p{L}+");
    private final Map<String, Double> weights;
    private final double threshold;

    public DictionaryModel(Map<String, Double> weights, double threshold) {
        if (!Double.isFinite(threshold) || weights.isEmpty()) throw new IllegalArgumentException("Invalid model");
        for (Map.Entry<String, Double> entry : weights.entrySet()) {
            if (!Double.isFinite(entry.getValue()) || !entry.getKey().matches("\\p{L}+")) {
                throw new IllegalArgumentException("Invalid model weight");
            }
        }
        this.weights = Map.copyOf(weights);
        this.threshold = threshold;
    }

    public static DictionaryModel load(Path path, double threshold) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) { properties.load(reader); }
        Map<String, Double> weights = new HashMap<>();
        for (String word : properties.stringPropertyNames()) {
            weights.put(word.toLowerCase(Locale.ROOT), Double.parseDouble(properties.getProperty(word)));
        }
        return new DictionaryModel(weights, threshold);
    }

    @Override public String predict(String text) {
        double score = 0;
        Matcher words = WORD.matcher(text.toLowerCase(Locale.ROOT));
        while (words.find()) score += weights.getOrDefault(words.group(), 0.0);
        return score > threshold ? "positive" : "negative";
    }
}
