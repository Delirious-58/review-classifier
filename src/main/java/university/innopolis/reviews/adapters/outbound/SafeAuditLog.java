package university.innopolis.reviews.adapters.outbound;

import university.innopolis.reviews.domain.Ports;
import java.util.UUID;
import java.util.logging.Logger;

public final class SafeAuditLog implements Ports.Audit {
    private final Logger logger;
    public SafeAuditLog(Logger logger) { this.logger = logger; }

    @Override public void record(String requestId, String code, long durationNanos) {
        // The API generates IDs; parsing protects this adapter against forged log lines as well.
        String safeId = UUID.fromString(requestId).toString();
        String safeCode = switch (code) {
            case "CLASSIFIED", "PROCESSING_FAILED", "HTTP_REJECTED" -> code;
            default -> "UNKNOWN_OPERATION";
        };
        logger.info("requestId=" + safeId + " code=" + safeCode + " durationNanos=" + durationNanos);
    }
}
