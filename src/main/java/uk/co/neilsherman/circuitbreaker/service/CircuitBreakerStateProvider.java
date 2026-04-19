package uk.co.neilsherman.circuitbreaker.service;

import uk.co.neilsherman.circuitbreaker.model.CircuitBreakerState;

/**
 * Read-only state-query concern of the circuit breaker.
 * Clients that only observe state depend on this interface alone.
 */
public interface CircuitBreakerStateProvider {
    CircuitBreakerState getState();
    int getDownstreamFailureRate();
}
