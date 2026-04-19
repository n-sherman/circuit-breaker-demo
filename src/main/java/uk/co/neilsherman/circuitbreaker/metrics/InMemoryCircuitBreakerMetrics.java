package uk.co.neilsherman.circuitbreaker.metrics;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe in-memory implementation of {@link CircuitBreakerMetrics}.
 */
@Component
public class InMemoryCircuitBreakerMetrics implements CircuitBreakerMetrics {

    private final AtomicLong    totalRequests        = new AtomicLong();
    private final AtomicLong    totalSuccesses       = new AtomicLong();
    private final AtomicLong    totalFailures        = new AtomicLong();
    private final AtomicLong    totalBlocked         = new AtomicLong();
    private final AtomicInteger consecutiveFailures  = new AtomicInteger();
    private volatile long       openSinceMs          = 0;

    @Override public void incrementRequests()            { totalRequests.incrementAndGet(); }
    @Override public void incrementSuccesses()           { totalSuccesses.incrementAndGet(); }
    @Override public void incrementFailures()            { totalFailures.incrementAndGet(); }
    @Override public void incrementBlocked()             { totalBlocked.incrementAndGet(); }
    @Override public void resetConsecutiveFailures()     { consecutiveFailures.set(0); }
    @Override public void incrementConsecutiveFailures() { consecutiveFailures.incrementAndGet(); }
    @Override public void markOpen()                     { openSinceMs = System.currentTimeMillis(); }
    @Override public void markClosed()                   { openSinceMs = 0; }

    @Override public long getTotalRequests()      { return totalRequests.get(); }
    @Override public long getTotalSuccesses()     { return totalSuccesses.get(); }
    @Override public long getTotalFailures()      { return totalFailures.get(); }
    @Override public long getTotalBlocked()       { return totalBlocked.get(); }
    @Override public int  getConsecutiveFailures() { return consecutiveFailures.get(); }
    @Override public long getOpenSinceMs()        { return openSinceMs; }

    @Override
    public void reset() {
        totalRequests.set(0);
        totalSuccesses.set(0);
        totalFailures.set(0);
        totalBlocked.set(0);
        consecutiveFailures.set(0);
        openSinceMs = 0;
    }
}
