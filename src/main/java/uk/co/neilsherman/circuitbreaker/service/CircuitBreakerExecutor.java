package uk.co.neilsherman.circuitbreaker.service;

import uk.co.neilsherman.circuitbreaker.model.RequestResult;

/**
 * Request-execution concern of the circuit breaker.
 * Clients that only fire requests depend on this interface alone.
 */
public interface CircuitBreakerExecutor {
    RequestResult fireRequest();
    RequestResult fireRequestProgrammatic();
}
