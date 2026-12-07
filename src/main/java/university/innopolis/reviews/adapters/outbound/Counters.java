package university.innopolis.reviews.adapters.outbound;

import university.innopolis.reviews.domain.Ports;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

public final class Counters implements Ports.Metrics {
    private final AtomicLong total = new AtomicLong();
    private final AtomicLong errors = new AtomicLong();
    private final AtomicLong duration = new AtomicLong();
    @Override public void record(boolean success, long durationNanos) {
        total.incrementAndGet();
        if (!success) errors.incrementAndGet();
        duration.addAndGet(durationNanos);
    }
    public String prometheus() {
        return "# TYPE review_processing_total counter\nreview_processing_total " + total.get()
                + "\n# TYPE review_processing_errors_total counter\nreview_processing_errors_total " + errors.get()
                + "\n# TYPE review_processing_duration_seconds_sum counter\nreview_processing_duration_seconds_sum "
                + String.format(Locale.ROOT, "%.9f", duration.get() / 1_000_000_000.0) + "\n";
    }
}
