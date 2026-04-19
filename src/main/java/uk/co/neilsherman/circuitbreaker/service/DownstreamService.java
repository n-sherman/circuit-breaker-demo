package uk.co.neilsherman.circuitbreaker.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * DownstreamService
 *
 * Simulates a real downstream dependency (e.g. a payment gateway, third-party API,
 * or a database). The failure rate is controllable at runtime so you can demonstrate
 * the circuit breaker tripping and recovering.
 *
 * In production code this class would make an actual HTTP call, JDBC query, etc.
 * The circuit breaker wraps the call in CircuitBreakerService — not here — keeping
 * the resilience concern separated from the business logic.
 */
@Service
public class DownstreamService implements ExternalService {

    private static final Logger log = LoggerFactory.getLogger(DownstreamService.class);

    /** 0–100: percentage of calls that will throw a RuntimeException */
    private volatile int failureRatePercent = 0;

    /** milliseconds to sleep before returning, simulating a slow downstream */
    private volatile int latencyMs = 0;

    private final AtomicInteger callCount = new AtomicInteger(0);

    /**
     * Simulated remote call.
     *
     * @return a string payload representing a successful response
     * @throws RuntimeException when simulating a downstream failure
     */
    public String call() {
        int call = callCount.incrementAndGet();
        boolean shouldFail = Math.random() * 100 < failureRatePercent;

        if (latencyMs > 0) {
            try { Thread.sleep(latencyMs); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
        }

        if (shouldFail) {
            log.debug("Call #{} — SIMULATED FAILURE (failure rate: {}%)", call, failureRatePercent);
            throw new RuntimeException(
                "Downstream service unavailable (simulated failure — rate: " + failureRatePercent + "%)");
        }

        log.debug("Call #{} — SUCCESS (latency: {}ms)", call, latencyMs);
        return "Response from downstream service (call #" + call + ")";
    }

    public void setFailureRatePercent(final int rate) {
        this.failureRatePercent = Math.clamp(rate, 0, 100);
        log.info("Downstream failure rate set to {}%", this.failureRatePercent);
    }

    public int getFailureRatePercent() {
        return failureRatePercent;
    }

    public void setLatencyMs(final int ms) {
        this.latencyMs = Math.max(0, ms);
        log.info("Downstream latency set to {}ms", this.latencyMs);
    }

    public int getLatencyMs() {
        return latencyMs;
    }

    public void reset() {
        callCount.set(0);
        failureRatePercent = 0;
        latencyMs = 0;
    }
}
