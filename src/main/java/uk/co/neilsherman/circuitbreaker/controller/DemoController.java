package uk.co.neilsherman.circuitbreaker.controller;

import uk.co.neilsherman.circuitbreaker.model.CircuitBreakerState;
import uk.co.neilsherman.circuitbreaker.model.ConfigRequest;
import uk.co.neilsherman.circuitbreaker.model.RequestResult;
import uk.co.neilsherman.circuitbreaker.service.CircuitBreakerConfigurator;
import uk.co.neilsherman.circuitbreaker.service.CircuitBreakerExecutor;
import uk.co.neilsherman.circuitbreaker.service.CircuitBreakerStateProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * DemoController
 *
 * REST API consumed by the dashboard UI. All endpoints return JSON.
 *
 * POST /api/request                — fire one request (annotation-based CB)
 * POST /api/request/programmatic   — fire one request (programmatic CB)
 * GET  /api/state                  — current CB state + metrics
 * POST /api/failure-rate           — set downstream failure simulation %
 * POST /api/config                 — update CB thresholds at runtime
 * POST /api/reset                  — reset everything
 */
@RestController
@RequestMapping("/api")
@CrossOrigin   // Allow the dashboard to call from any origin during dev
public class DemoController {

    private static final Logger log = LoggerFactory.getLogger(DemoController.class);

    private final CircuitBreakerExecutor      executor;
    private final CircuitBreakerStateProvider stateProvider;
    private final CircuitBreakerConfigurator  configurator;

    public DemoController(final CircuitBreakerExecutor executor,
                          final CircuitBreakerStateProvider stateProvider,
                          final CircuitBreakerConfigurator configurator) {
        this.executor      = executor;
        this.stateProvider = stateProvider;
        this.configurator  = configurator;
    }

    /**
     * Fire a single request through the annotation-driven circuit breaker.
     */
    @PostMapping("/request")
    public ResponseEntity<RequestResult> fireRequest() {
        return ResponseEntity.ok(executor.fireRequest());
    }

    /**
     * Same behaviour using the programmatic decoration style.
     */
    @PostMapping("/request/programmatic")
    public ResponseEntity<RequestResult> fireRequestProgrammatic() {
        return ResponseEntity.ok(executor.fireRequestProgrammatic());
    }

    /**
     * Returns a full snapshot of the circuit breaker for the dashboard.
     */
    @GetMapping("/state")
    public ResponseEntity<CircuitBreakerState> getState() {
        return ResponseEntity.ok(stateProvider.getState());
    }

    /**
     * Set the percentage of downstream calls that will fail.
     * Body: { "rate": 70 }
     */
    @PostMapping("/failure-rate")
    public ResponseEntity<Map<String, Object>> setFailureRate(@RequestBody final Map<String, Integer> body) {
        int rate = body.getOrDefault("rate", 0);
        configurator.setDownstreamFailureRate(rate);
        log.info("Downstream failure rate set to {}%", rate);
        return ResponseEntity.ok(Map.of(
                "failureRatePercent", rate,
                "message", "Downstream failure rate updated to " + rate + "%"
        ));
    }

    /**
     * Update circuit breaker configuration at runtime.
     * Only non-null fields in the request body are applied; the rest fall back to
     * current live values via {@link ConfigRequest#withDefaults}.
     */
    @PostMapping("/config")
    public ResponseEntity<Map<String, String>> updateConfig(@RequestBody final ConfigRequest config) {
        ConfigRequest effective = config.withDefaults(stateProvider.getState());
        configurator.reconfigure(
                effective.failureRateThreshold(),
                effective.slidingWindowSize(),
                effective.minimumNumberOfCalls(),
                effective.waitDurationSeconds()
        );
        return ResponseEntity.ok(Map.of(
                "message",               "Configuration updated",
                "failureRateThreshold",  effective.failureRateThreshold() + "%",
                "slidingWindowSize",     String.valueOf(effective.slidingWindowSize()),
                "minimumNumberOfCalls",  String.valueOf(effective.minimumNumberOfCalls()),
                "waitDurationSeconds",   effective.waitDurationSeconds() + "s"
        ));
    }

    /**
     * Set the simulated response latency on the downstream service.
     * Body: { "ms": 1500 }
     */
    @PostMapping("/latency")
    public ResponseEntity<Map<String, Object>> setLatency(@RequestBody final Map<String, Integer> body) {
        int ms = body.getOrDefault("ms", 0);
        configurator.setDownstreamLatency(ms);
        log.info("Downstream latency set to {}ms", ms);
        return ResponseEntity.ok(Map.of(
                "latencyMs", ms,
                "message", "Downstream latency set to " + ms + "ms"
        ));
    }

    /**
     * Reset all counters and return the circuit breaker to CLOSED state.
     */
    @PostMapping("/reset")
    public ResponseEntity<Map<String, String>> reset() {
        configurator.reset();
        return ResponseEntity.ok(Map.of("message", "Circuit breaker and counters reset to initial state"));
    }
}
