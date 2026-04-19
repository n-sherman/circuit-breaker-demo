package uk.co.neilsherman.circuitbreaker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Circuit Breaker Demo — Spring Boot + Resilience4j
 *
 * Start the app, then open http://localhost:8080 to see the live dashboard.
 *
 * Key endpoints:
 *   POST /api/request          — fire a single request through the circuit breaker
 *   GET  /api/state            — current breaker state + metrics
 *   POST /api/config           — update failureRate / threshold at runtime
 *   POST /api/reset            — reset metrics and reopen the breaker
 *   GET  /actuator/health      — Spring Actuator health (includes circuitbreakers)
 *   GET  /actuator/circuitbreakers — Resilience4j circuit breaker states
 */
@SpringBootApplication
public class CircuitBreakerDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(CircuitBreakerDemoApplication.class, args);
    }
}
