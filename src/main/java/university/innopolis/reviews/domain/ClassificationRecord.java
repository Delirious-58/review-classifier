package university.innopolis.reviews.domain;

/** Only metadata leaves the processing use case for storage or delivery. */
public record ClassificationRecord(String reviewId, String sentiment, boolean critical, String requestId) {}
