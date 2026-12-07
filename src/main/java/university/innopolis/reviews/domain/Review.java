package university.innopolis.reviews.domain;

/** Validated input; the domain has no HTTP, JSON or filesystem dependencies. */
public record Review(String reviewId, String text, int rating) {
    public Review {
        if (reviewId == null || text == null) {
            throw new IllegalArgumentException("Required field is missing");
        }
        reviewId = reviewId.trim();
        text = text.trim();
        if (reviewId.isEmpty() || text.isEmpty() || rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Invalid review");
        }
    }

    public static Review validate(String id, String text, Integer rating, int maxId, int maxText) {
        if (rating == null) throw new IllegalArgumentException("Rating is required");
        Review review = new Review(id, text, rating);
        if (review.reviewId.length() > maxId || review.text.length() > maxText) {
            throw new IllegalArgumentException("Field length exceeded");
        }
        return review;
    }

    public boolean critical() { return rating <= 2; }
}
