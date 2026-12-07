package university.innopolis.reviews.application;

import university.innopolis.reviews.domain.ClassificationRecord;
import university.innopolis.reviews.domain.Ports;
import university.innopolis.reviews.domain.Review;

public final class ClassifyReview {
    private final Ports.Model model;
    private final Ports.ResultStore store;
    private final Ports.CriticalReviewQueue queue;
    private final Ports.Audit audit;
    private final Ports.Metrics metrics;

    public ClassifyReview(Ports.Model model, Ports.ResultStore store,
                          Ports.CriticalReviewQueue queue, Ports.Audit audit, Ports.Metrics metrics) {
        this.model = model;
        this.store = store;
        this.queue = queue;
        this.audit = audit;
        this.metrics = metrics;
    }

    public ClassificationRecord execute(Review review, String requestId) {
        long start = System.nanoTime();
        boolean success = false;
        try {
            String sentiment = model.predict(review.text());
            if (!"positive".equals(sentiment) && !"negative".equals(sentiment)) {
                throw new IllegalStateException("Unsupported model output");
            }
            ClassificationRecord record = new ClassificationRecord(
                    review.reviewId(), sentiment, review.critical(), requestId);
            store.save(record);
            if (record.critical()) queue.enqueue(record);
            success = true;
            return record;
        } finally {
            long duration = System.nanoTime() - start;
            metrics.record(success, duration);
            audit.record(requestId, success ? "CLASSIFIED" : "PROCESSING_FAILED", duration);
        }
    }
}
