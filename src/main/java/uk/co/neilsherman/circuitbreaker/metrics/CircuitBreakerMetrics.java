package uk.co.neilsherman.circuitbreaker.metrics;

/**
 * Abstraction over aggregate metrics tracking for a circuit breaker.
 * Separates the metrics concern from circuit-breaker execution logic,
 * and allows alternative implementations (e.g. Micrometer, in-memory).
 */
public interface CircuitBreakerMetrics {
    void incrementRequests();
    void incrementSuccesses();
    void incrementFailures();
    void incrementBlocked();
    void resetConsecutiveFailures();
    void incrementConsecutiveFailures();
    void markOpen();
    void markClosed();

    long getTotalRequests();
    long getTotalSuccesses();
    long getTotalFailures();
    long getTotalBlocked();
    int  getConsecutiveFailures();
    long getOpenSinceMs();

    void reset();
}
