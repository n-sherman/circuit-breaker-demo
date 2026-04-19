package uk.co.neilsherman.circuitbreaker.service;

/**
 * Configuration and lifecycle concern of the circuit breaker.
 * Clients that only reconfigure or reset depend on this interface alone.
 */
public interface CircuitBreakerConfigurator {
    void reconfigure(int failureRateThreshold, int slidingWindowSize,
                     int minimumCalls, int waitSeconds);
    void setDownstreamFailureRate(int rate);
    void setDownstreamLatency(int ms);
    void reset();
}
