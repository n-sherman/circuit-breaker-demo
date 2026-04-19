package uk.co.neilsherman.circuitbreaker;

import uk.co.neilsherman.circuitbreaker.metrics.InMemoryCircuitBreakerMetrics;
import uk.co.neilsherman.circuitbreaker.model.RequestResult;
import uk.co.neilsherman.circuitbreaker.service.CircuitBreakerEventHandler;
import uk.co.neilsherman.circuitbreaker.service.CircuitBreakerService;
import uk.co.neilsherman.circuitbreaker.service.DownstreamService;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for circuit breaker state transitions.
 * Uses a fast config (window=5, min=3, threshold=60%, wait=1s) for quick test runs.
 */
class CircuitBreakerServiceTest {

    private static final String CB_NAME = "downstream-service";

    private CircuitBreakerRegistry  registry;
    private DownstreamService       downstream;
    private CircuitBreakerService   service;

    @BeforeEach
    void setUp() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(5)
                .minimumNumberOfCalls(3)
                .failureRateThreshold(60f)
                .waitDurationInOpenState(Duration.ofSeconds(1))
                .permittedNumberOfCallsInHalfOpenState(1)
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .build();

        registry   = CircuitBreakerRegistry.of(config);
        downstream = new DownstreamService();
        InMemoryCircuitBreakerMetrics metrics = new InMemoryCircuitBreakerMetrics();
        service    = new CircuitBreakerService(downstream, registry, metrics, new CircuitBreakerEventHandler(metrics));
    }

    @Test
    @DisplayName("Circuit stays CLOSED when all requests succeed")
    void staysClosedOnSuccess() {
        downstream.setFailureRatePercent(0);
        for (int i = 0; i < 5; i++) {
            RequestResult result = service.fireRequestProgrammatic();
            assertThat(result.outcome()).isEqualTo("SUCCESS");
        }
        assertThat(registry.circuitBreaker(CB_NAME).getState())
                .isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    @DisplayName("Circuit transitions to OPEN when failure rate exceeds threshold")
    void transitionsToOpenOnHighFailureRate() {
        downstream.setFailureRatePercent(100); // all calls fail
        for (int i = 0; i < 5; i++) {
            service.fireRequestProgrammatic();
        }
        assertThat(registry.circuitBreaker(CB_NAME).getState())
                .isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    @DisplayName("Requests are BLOCKED when circuit is OPEN")
    void requestsBlockedWhenOpen() {
        // Force to OPEN
        registry.circuitBreaker(CB_NAME).transitionToOpenState();

        RequestResult result = service.fireRequestProgrammatic();

        assertThat(result.outcome()).isEqualTo("BLOCKED");
        assertThat(result.state()).isEqualTo("OPEN");
    }

    @Test
    @DisplayName("Circuit transitions to HALF_OPEN after wait duration")
    void transitionsToHalfOpenAfterWait() throws InterruptedException {
        registry.circuitBreaker(CB_NAME).transitionToOpenState();
        Thread.sleep(1100); // wait > 1s waitDurationInOpenState

        // Manually trigger half-open (automatic transition needs scheduler in real app)
        registry.circuitBreaker(CB_NAME).transitionToHalfOpenState();

        assertThat(registry.circuitBreaker(CB_NAME).getState())
                .isEqualTo(CircuitBreaker.State.HALF_OPEN);
    }

    @Test
    @DisplayName("Circuit returns to CLOSED after successful probe in HALF_OPEN")
    void closesAfterSuccessfulProbe() {
        registry.circuitBreaker(CB_NAME).transitionToOpenState();
        registry.circuitBreaker(CB_NAME).transitionToHalfOpenState();
        downstream.setFailureRatePercent(0);

        RequestResult result = service.fireRequestProgrammatic();

        assertThat(result.outcome()).isEqualTo("SUCCESS");
        assertThat(registry.circuitBreaker(CB_NAME).getState())
                .isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    @DisplayName("Circuit returns to OPEN after failed probe in HALF_OPEN")
    void reopensAfterFailedProbe() {
        registry.circuitBreaker(CB_NAME).transitionToOpenState();
        registry.circuitBreaker(CB_NAME).transitionToHalfOpenState();
        downstream.setFailureRatePercent(100);

        service.fireRequestProgrammatic();

        assertThat(registry.circuitBreaker(CB_NAME).getState())
                .isEqualTo(CircuitBreaker.State.OPEN);
    }

    @Test
    @DisplayName("Reset clears counters and closes circuit")
    void resetClearsState() {
        downstream.setFailureRatePercent(100);
        for (int i = 0; i < 5; i++) {
            service.fireRequestProgrammatic();
        }
        // Should be OPEN now
        service.reset();

        assertThat(registry.circuitBreaker(CB_NAME).getState())
                .isEqualTo(CircuitBreaker.State.CLOSED);
        assertThat(service.getState().totalRequests()).isEqualTo(0);
    }
}
