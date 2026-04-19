package uk.co.neilsherman.circuitbreaker.service;

import uk.co.neilsherman.circuitbreaker.metrics.CircuitBreakerMetrics;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Registers Resilience4j event listeners on a {@link CircuitBreaker} instance
 * and translates state-transition events into metric updates.
 */
@Component
public class CircuitBreakerEventHandler {

    private static final Logger log = LoggerFactory.getLogger(CircuitBreakerEventHandler.class);

    private final CircuitBreakerMetrics metrics;

    public CircuitBreakerEventHandler(final CircuitBreakerMetrics metrics) {
        this.metrics = metrics;
    }

    public void register(final CircuitBreaker cb) {
        cb.getEventPublisher()
          .onStateTransition(event -> {
              log.info("State transition: {} → {}",
                       event.getStateTransition().getFromState(),
                       event.getStateTransition().getToState());
              switch (event.getStateTransition().getToState()) {
                  case OPEN                -> metrics.markOpen();
                  case CLOSED, HALF_OPEN   -> metrics.markClosed();
                  default                  -> {}
              }
          })
          .onCallNotPermitted(event -> log.debug("Call not permitted — circuit is OPEN"));
    }
}
