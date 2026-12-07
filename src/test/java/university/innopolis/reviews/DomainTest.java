package university.innopolis.reviews;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import university.innopolis.reviews.domain.Review;
import university.innopolis.reviews.adapters.outbound.DictionaryModel;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class DomainTest {
    @ParameterizedTest
    @CsvSource({"1,true", "2,true", "3,false", "4,false", "5,false"})
    void criticalityDependsOnRating(int rating, boolean expected) {
        assertEquals(expected, new Review("id", "Отличный товар", rating).critical());
    }

    @ParameterizedTest
    @ValueSource(ints={-1, 0, 6, 100})
    void invalidRatingsAreRejected(int rating) {
        assertThrows(IllegalArgumentException.class, () -> new Review("id", "text", rating));
    }

    @Test void trimmingAndExactLengthBoundaries() {
        Review review = Review.validate("  " + "i".repeat(100) + " ", "x".repeat(5000), 5, 100, 5000);
        assertEquals(100, review.reviewId().length());
        assertEquals(5000, review.text().length());
        assertThrows(IllegalArgumentException.class,
                () -> Review.validate("i".repeat(101), "text", 5, 100, 5000));
        assertThrows(IllegalArgumentException.class,
                () -> Review.validate("id", "x".repeat(5001), 5, 100, 5000));
    }

    @Test void missingAndBlankFieldsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> Review.validate(null, "x", 5, 100, 5000));
        assertThrows(IllegalArgumentException.class, () -> Review.validate("id", null, 5, 100, 5000));
        assertThrows(IllegalArgumentException.class, () -> Review.validate("id", "x", null, 100, 5000));
        assertThrows(IllegalArgumentException.class, () -> Review.validate(" ", "x", 5, 100, 5000));
        assertThrows(IllegalArgumentException.class, () -> Review.validate("id", "\t\n ", 5, 100, 5000));
    }

    @Test void dictionaryHasExplicitNormalizationAndZeroPolicy() {
        var model = new DictionaryModel(Map.of("отличный", 2.0, "брак", -3.0), 0);
        assertEquals("positive", model.predict("ОТЛИЧНЫЙ!!!"));
        assertEquals("negative", model.predict("отличный, но брак"));
        assertEquals("negative", model.predict("Неизвестные слова"));
        assertEquals("positive", model.predict("отличный отличный брак"));
    }

    @Test void modelCopiesWeightsAndUsesConfiguredThreshold() {
        var weights = new java.util.HashMap<>(Map.of("good", 2.0));
        var model = new DictionaryModel(weights, 2);
        weights.put("good", 50.0);
        assertEquals("negative", model.predict("good"));
        assertEquals("positive", model.predict("good good"));
        assertThrows(IllegalArgumentException.class,
                () -> new DictionaryModel(Map.of("bad", Double.NaN), 0));
    }
}
