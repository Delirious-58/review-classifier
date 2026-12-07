package university.innopolis.reviews.adapters.inbound;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import university.innopolis.reviews.domain.Review;
import java.io.IOException;
import java.util.Set;

public final class JsonCodec {
    private static final Set<String> FIELDS = Set.of("reviewId", "text", "rating");
    private JsonCodec() {}

    public static ObjectMapper createMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
        mapper.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        return mapper;
    }

    public static Review parseReview(ObjectMapper mapper, byte[] body, int maxId, int maxText) throws IOException {
        JsonNode node = mapper.readTree(body);
        if (node == null || !node.isObject() || node.size() != FIELDS.size()) {
            throw new IllegalArgumentException("Expected review object");
        }
        var names = node.fieldNames();
        while (names.hasNext()) {
            if (!FIELDS.contains(names.next())) throw new IllegalArgumentException("Unknown field");
        }
        JsonNode id = node.get("reviewId"), text = node.get("text"), rating = node.get("rating");
        if (id == null || !id.isTextual() || text == null || !text.isTextual()
                || rating == null || !rating.isIntegralNumber() || !rating.canConvertToInt()) {
            throw new IllegalArgumentException("Invalid field types");
        }
        // The wire schema also bounds the original string, before normalization.
        if (id.textValue().length() > maxId || text.textValue().length() > maxText) {
            throw new IllegalArgumentException("Field length exceeded");
        }
        return Review.validate(id.textValue(), text.textValue(), rating.intValue(), maxId, maxText);
    }
}
