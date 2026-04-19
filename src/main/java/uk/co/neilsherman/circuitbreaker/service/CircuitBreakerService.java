package uk.co.neilsherman.circuitbreaker.service;

import uk.co.neilsherman.circuitbreaker.metrics.CircuitBreakerMetrics;
import uk.co.neilsherman.circuitbreaker.model.CircuitBreakerState;
import uk.co.neilsherman.circuitbreaker.model.RequestResult;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * CircuitBreakerService
 * <p>
 * Wraps calls to an {@link ExternalService} with a Resilience4j circuit breaker.
 * <p>
 * Pattern summary
 * <p>
 * CLOSED  (failure rate ≥ threshold)    ->  OPEN
 * OPEN    (waitDuration elapsed)        ->  HALF_OPEN
 * HALF_OPEN (probe succeeds)            ->  CLOSED
 * HALF_OPEN (probe fails)               -> OPEN
 * <p>
 * Two usage styles are demonstrated:
 * <p>
 * 1. Annotation-driven  — {@code @CircuitBreaker} on {@link #fireRequest()}.
 * 2. Programmatic       — {@link #fireRequestProgrammatic()} decorates a Supplier directly.
 * <p>
 */
@Service
public class CircuitBreakerService
        implements CircuitBreakerExecutor, CircuitBreakerStateProvider, CircuitBreakerConfigurator {

    private static final Logger log = LoggerFactory.getLogger(CircuitBreakerService.class);
    private static final String CB_NAME = "downstream-service";

    private final ExternalService externalService;
    private final CircuitBreakerRegistry registry;
    private final CircuitBreakerMetrics metrics;
    private final CircuitBreakerEventHandler eventHandler;

    public CircuitBreakerService(final ExternalService externalService,
                                 final CircuitBreakerRegistry registry,
                                 final CircuitBreakerMetrics metrics,
                                 final CircuitBreakerEventHandler eventHandler) {
        this.externalService = externalService;
        this.registry = registry;
        this.metrics = metrics;
        this.eventHandler = eventHandler;
        eventHandler.register(registry.circuitBreaker(CB_NAME));
    }

    //
    // CircuitBreakerExecutor — Style 1: Annotation-driven
    //

    @Override
    @io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker(name = CB_NAME, fallbackMethod = "fallback")
    public RequestResult fireRequest() {
        metrics.incrementRequests();
        try {
            String response = externalService.call();
            metrics.incrementSuccesses();
            metrics.resetConsecutiveFailures();
            log.info("Request succeeded: {}", response);
            return RequestResult.success(currentStateName());
        } catch (RuntimeException ex) {
            metrics.incrementFailures();
            metrics.incrementConsecutiveFailures();
            log.warn("Request failed: {}", ex.getMessage());
            throw ex;   // Re-throw so Resilience4j records the failure
        }
    }

    /**
     * Invoked by Spring when the circuit is OPEN (CallNotPermittedException).
     * Signature must match {@link #fireRequest()} plus a Throwable parameter.
     */
    @SuppressWarnings("unused")
    private RequestResult fallback(final CallNotPermittedException ex) {
        metrics.incrementRequests();
        metrics.incrementBlocked();
        log.warn("Circuit OPEN — request blocked by fallback");
        return RequestResult.blocked(currentStateName());
    }

    @SuppressWarnings("unused")
    private RequestResult fallback(final RuntimeException ex) {
        // Called when downstream throws but the circuit hasn't opened yet.
        return RequestResult.failure(currentStateName(), ex.getMessage());
    }

    //
    // CircuitBreakerExecutor — Style 2: Programmatic
    //

    @Override
    public RequestResult fireRequestProgrammatic() {
        CircuitBreaker cb = registry.circuitBreaker(CB_NAME);

        var decorated = CircuitBreaker.decorateSupplier(cb, () -> {
            metrics.incrementRequests();
            String response = externalService.call();
            metrics.incrementSuccesses();
            metrics.resetConsecutiveFailures();
            return RequestResult.success(currentStateName());
        });

        try {
            return decorated.get();
        } catch (CallNotPermittedException ex) {
            metrics.incrementRequests();
            metrics.incrementBlocked();
            return RequestResult.blocked(currentStateName());
        } catch (RuntimeException ex) {
            metrics.incrementFailures();
            metrics.incrementConsecutiveFailures();
            return RequestResult.failure(currentStateName(), ex.getMessage());
        }
    }

    //
    // CircuitBreakerStateProvider
    //

    @Override
    public CircuitBreakerState getState() {
        CircuitBreaker cb = registry.circuitBreaker(CB_NAME);
        var cbMet = cb.getMetrics();
        var config = cb.getCircuitBreakerConfig();

        return new CircuitBreakerState(
                cb.getState().name(),
                cbMet.getFailureRate(),
                cbMet.getSlowCallRate(),
                (int) config.getSlowCallRateThreshold(),
                cbMet.getNumberOfBufferedCalls(),
                cbMet.getNumberOfSuccessfulCalls(),
                cbMet.getNumberOfFailedCalls(),
                cbMet.getNumberOfNotPermittedCalls(),
                metrics.getTotalRequests(),
                metrics.getTotalBlocked(),
                metrics.getTotalSuccesses(),
                metrics.getTotalFailures(),
                metrics.getConsecutiveFailures(),
                (int) config.getFailureRateThreshold(),
                metrics.getOpenSinceMs()
        );
    }

    @Override
    public int getDownstreamFailureRate() {
        return externalService.getFailureRatePercent();
    }

    //
    // CircuitBreakerConfigurator
    //

    @Override
    public void reconfigure(final int failureRateThreshold, final int slidingWindowSize,
                            final int minimumCalls, final int waitSeconds) {
        CircuitBreakerConfig newConfig = CircuitBreakerConfig
                .from(registry.circuitBreaker(CB_NAME).getCircuitBreakerConfig())
                .failureRateThreshold(failureRateThreshold)
                .slidingWindowSize(slidingWindowSize)
                .minimumNumberOfCalls(minimumCalls)
                .waitDurationInOpenState(Duration.ofSeconds(waitSeconds))
                .build();

        registry.replace(CB_NAME, registry.circuitBreaker(CB_NAME, newConfig));
        eventHandler.register(registry.circuitBreaker(CB_NAME));
        log.info("Circuit breaker reconfigured — failureRate={}%, window={}, min={}, wait={}s",
                failureRateThreshold, slidingWindowSize, minimumCalls, waitSeconds);
    }

    @Override
    public void setDownstreamFailureRate(final int rate) {
        externalService.setFailureRatePercent(rate);
    }

    @Override
    public void setDownstreamLatency(final int ms) {
        externalService.setLatencyMs(ms);
    }

    @Override
    public void reset() {
        externalService.reset();
        metrics.reset();
        registry.circuitBreaker(CB_NAME).transitionToClosedState();
        log.info("Circuit breaker and counters reset");
    }

    //
    // Helpers
    //

    private String currentStateName() {
        return registry.circuitBreaker(CB_NAME).getState().name();
    }
}
