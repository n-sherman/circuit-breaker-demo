package uk.co.neilsherman.circuitbreaker.model;

/**
 * Snapshot of the circuit breaker state for the dashboard.
 */
public record CircuitBreakerState(
        String  state,                  // CLOSED | OPEN | HALF_OPEN | DISABLED | FORCED_OPEN
        float   failureRate,            // percentage 0–100 (or -1 if not enough calls)
        float   slowCallRate,           // percentage 0–100 (or -1 if not enough calls)
        int     slowCallThreshold,      // configured slow-call rate threshold %
        int     bufferedCalls,
        int     successfulCalls,
        int     failedCalls,
        long    notPermittedCalls,      // requests blocked while OPEN
        long    totalRequests,
        long    totalBlocked,
        long    totalSuccesses,
        long    totalFailures,
        int     consecutiveFailures,
        int     failureThreshold,       // configured failure rate threshold %
        long    openSinceMs             // epoch ms when circuit opened, 0 if closed
) {}
