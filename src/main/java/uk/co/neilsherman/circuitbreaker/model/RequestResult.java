package uk.co.neilsherman.circuitbreaker.model;

/**
 * Result of a single request fired through the circuit breaker.
 */
public record RequestResult(
        String outcome,        // "SUCCESS" | "FAILURE" | "BLOCKED"
        String state,          // "CLOSED" | "OPEN" | "HALF_OPEN"
        String message,
        long   timestampMs
) {
    public static RequestResult success(String state) {
        return new RequestResult("SUCCESS", state, "Served live data from downstream service", System.currentTimeMillis());
    }

    public static RequestResult failure(String state, String reason) {
        return new RequestResult("FAILURE", state, "Downstream failed → fallback: serving cached data", System.currentTimeMillis());
    }

    public static RequestResult blocked(String state) {
        return new RequestResult("BLOCKED", state, "Circuit OPEN — fast-rejected, no downstream call → fallback: serving cached data", System.currentTimeMillis());
    }
}
