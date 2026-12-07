package university.innopolis.reviews.domain;

public final class Ports {
    private Ports() {}
    public interface Model { String predict(String text); }
    public interface ResultStore { void save(ClassificationRecord record); }
    public interface CriticalReviewQueue { void enqueue(ClassificationRecord record); }
    public interface Audit { void record(String requestId, String code, long durationNanos); }
    public interface Metrics { void record(boolean success, long durationNanos); }
}
