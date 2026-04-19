package uk.co.neilsherman.circuitbreaker.model;

/**
 * Runtime configuration update request.
 * All fields are optional — only non-null values are applied.
 */
public record ConfigRequest(
        Integer failureRateThreshold,      // 1–100 percentage
        Integer slidingWindowSize,         // number of calls in the window
        Integer minimumNumberOfCalls,      // calls before failure rate is calculated
        Integer waitDurationSeconds        // seconds the breaker stays OPEN
) {
    /**
     * Returns a new ConfigRequest with any null fields replaced by sensible defaults.
     * The current live config provides the failureRateThreshold default so that
     * callers who only want to change one field don't inadvertently reset the others.
     */
    public ConfigRequest withDefaults(CircuitBreakerState current) {
        return new ConfigRequest(
                failureRateThreshold != null ? failureRateThreshold : current.failureThreshold(),
                slidingWindowSize    != null ? slidingWindowSize    : 10,
                minimumNumberOfCalls != null ? minimumNumberOfCalls : 5,
                waitDurationSeconds  != null ? waitDurationSeconds  : 5
        );
    }
}
