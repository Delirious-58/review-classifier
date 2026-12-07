package university.innopolis.reviews;

import org.junit.jupiter.api.Test;
import university.innopolis.reviews.application.ClassifyReview;
import university.innopolis.reviews.domain.Review;
import university.innopolis.reviews.domain.Ports;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class UseCaseTest {
    @Test void positiveTextWithLowRatingStillQueuesAfterStorage() {
        List<String> operations = new ArrayList<>();
        var useCase = new ClassifyReview(t -> "positive", r -> operations.add("save"),
                r -> operations.add("queue"), (id, code, nanos) -> operations.add(code),
                (ok, nanos) -> operations.add("metric:" + ok));
        var result = useCase.execute(new Review("r1", "Отличный товар", 1), "test-id");
        assertTrue(result.critical());
        assertEquals("positive", result.sentiment());
        assertEquals(List.of("save", "queue", "metric:true", "CLASSIFIED"), operations);
    }

    @Test void negativeHighRatingDoesNotQueue() {
        var useCase = new ClassifyReview(t -> "negative", r -> {},
                r -> fail("Noncritical review must not be queued"), (id, c, n) -> {}, (ok, n) -> {});
        assertFalse(useCase.execute(new Review("id", "Плохой товар", 4), "id").critical());
    }

    @Test void storageFailureStopsDeliveryAndIsCounted() {
        List<String> operations = new ArrayList<>();
        var useCase = new ClassifyReview(t -> "negative", r -> { throw new IllegalStateException("test failure"); },
                r -> fail("Queue must not run after failed store"), (id,c,n) -> operations.add(c),
                (ok,n) -> operations.add("metric:" + ok));
        assertThrows(IllegalStateException.class,
                () -> useCase.execute(new Review("id", "Брак", 1), "id"));
        assertEquals(List.of("metric:false", "PROCESSING_FAILED"), operations);
    }

    @Test void queueFailureIsPropagatedAndNotReportedAsSuccess() {
        List<Boolean> recorded = new ArrayList<>();
        var useCase = new ClassifyReview(t -> "negative", r -> {},
                r -> { throw new IllegalStateException("queue failed"); }, (id,c,n) -> {},
                (ok,n) -> recorded.add(ok));
        assertThrows(IllegalStateException.class,
                () -> useCase.execute(new Review("id", "Брак", 1), "id"));
        assertEquals(List.of(false), recorded);
    }

    @Test void invalidModelOutputIsNotStored() {
        var useCase = new ClassifyReview(t -> "other", r -> fail("Invalid model result must not persist"),
                r -> fail("Must not queue"), (id,c,n) -> {}, (ok,n) -> assertFalse(ok));
        assertThrows(IllegalStateException.class,
                () -> useCase.execute(new Review("id", "text", 1), "id"));
    }
}
