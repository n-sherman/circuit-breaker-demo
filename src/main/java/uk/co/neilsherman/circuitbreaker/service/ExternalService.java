package uk.co.neilsherman.circuitbreaker.service;

/**
 * Abstraction over any downstream dependency the circuit breaker protects.
 * Decouples CircuitBreakerService from the concrete DownstreamService implementation.
 */
public interface ExternalService {
    String call();
    void setFailureRatePercent(int rate);
    int getFailureRatePercent();
    void setLatencyMs(int ms);
    int getLatencyMs();
    void reset();
}
