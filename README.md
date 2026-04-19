# Circuit Breaker Demo — Resilience4j + Spring Boot 3

A runnable demonstration of the **circuit breaker pattern** using [Resilience4j](https://resilience4j.readme.io/)
and Spring Boot 3. Includes a live HTML dashboard that visualises state transitions in real time.

---

## Quick start

### Prerequisites
- Java 21+
- Maven 3.9+

### Run
```bash
mvn spring-boot:run
```

Open **http://localhost:8080** in your browser.

---

## What's included

```
src/
├── main/
│   ├── java/com/demo/circuitbreaker/
│   │   ├── CircuitBreakerDemoApplication.java   Spring Boot entry point
│   │   ├── controller/
│   │   │   └── DemoController.java              REST API endpoints
│   │   ├── service/
│   │   │   ├── CircuitBreakerService.java        Resilience4j integration (annotated + programmatic)
│   │   │   └── DownstreamService.java            Simulated downstream dependency
│   │   └── model/
│   │       ├── RequestResult.java
│   │       ├── CircuitBreakerState.java
│   │       └── ConfigRequest.java
│   └── resources/
│       ├── application.properties               Resilience4j configuration
│       └── static/
│           └── index.html                       Live dashboard UI
└── test/
    └── java/com/demo/circuitbreaker/
        └── CircuitBreakerServiceTest.java        Unit tests for state transitions
```

---

## Demo walkthrough

### 1 — Happy path (circuit stays CLOSED)
1. Press **Start** with failure injection at 0%
2. Watch green packets flow through the pipeline
3. Failure rate stays at 0% — circuit remains CLOSED

### 2 — Trip the circuit
1. Drag **Failure injection** to 80%
2. Watch red (FAILURE) packets accumulate
3. Once the failure rate hits the threshold (default 50%), the circuit snaps to **OPEN**
4. All subsequent packets become grey (BLOCKED) — no calls reach the downstream service

### 3 — Recovery
1. Wait 5 seconds — the circuit auto-transitions to **HALF-OPEN**
2. One probe request is sent
   - If it succeeds → circuit returns to **CLOSED**
   - If it fails    → circuit snaps back to **OPEN** and the timeout restarts

### 4 — Adjust sensitivity live
- Reduce failure threshold to 30% → circuit trips faster
- Increase window size → circuit needs more data before deciding
- Shorten the open timeout → faster recovery attempts

---

## API reference

| Method | Endpoint                  | Description                                      |
|--------|---------------------------|--------------------------------------------------|
| POST   | `/api/request`            | Fire one request (annotation-driven CB)          |
| POST   | `/api/request/programmatic` | Fire one request (programmatic CB)             |
| GET    | `/api/state`              | Current CB state and all metrics                 |
| POST   | `/api/failure-rate`       | Set downstream failure % `{"rate": 70}`          |
| POST   | `/api/config`             | Update thresholds at runtime (see ConfigRequest) |
| POST   | `/api/reset`              | Reset counters and close the circuit             |
| GET    | `/actuator/health`        | Spring Actuator health (includes circuitbreakers)|
| GET    | `/actuator/circuitbreakers` | All CB states via Actuator                     |

---

## Two usage styles — see `CircuitBreakerService.java`

### Style 1: Annotation-driven
```java
@CircuitBreaker(name = "downstream-service", fallbackMethod = "fallback")
public RequestResult fireRequest() {
    return downstreamService.call();   // exception → CB records failure
}

private RequestResult fallback(CallNotPermittedException ex) {
    return RequestResult.blocked(currentStateName());  // circuit OPEN
}
```
Spring AOP wraps the method. Exceptions are recorded automatically.
The fallback is invoked when the circuit is OPEN or the call fails.

### Style 2: Programmatic
```java
CircuitBreaker cb = registry.circuitBreaker("downstream-service");
var decorated = CircuitBreaker.decorateSupplier(cb, () -> downstreamService.call());
try {
    return decorated.get();
} catch (CallNotPermittedException ex) {
    return RequestResult.blocked(cb.getState().name());
}
```
Useful in lambdas, reactive pipelines, or non-Spring-managed classes.

---

## Configuration reference (`application.properties`)

```properties
# Failure rate threshold to open the circuit
resilience4j.circuitbreaker.instances.downstream-service.failure-rate-threshold=50

# Number of calls in the sliding window
resilience4j.circuitbreaker.instances.downstream-service.sliding-window-size=10

# Minimum calls before failure rate is calculated
resilience4j.circuitbreaker.instances.downstream-service.minimum-number-of-calls=5

# Time the circuit stays OPEN before transitioning to HALF_OPEN
resilience4j.circuitbreaker.instances.downstream-service.wait-duration-in-open-state=5s

# Number of probe calls allowed in HALF_OPEN state
resilience4j.circuitbreaker.instances.downstream-service.permitted-number-of-calls-in-half-open-state=1
```

All values can also be changed at runtime via `POST /api/config`.

---

## Running the tests
```bash
mvn test
```

Tests verify:
- Circuit stays CLOSED on 0% failures
- Circuit transitions to OPEN when failure rate exceeds threshold
- Requests are BLOCKED when circuit is OPEN
- Circuit transitions to HALF_OPEN after wait duration
- Circuit returns to CLOSED after a successful probe
- Circuit returns to OPEN after a failed probe
- Reset clears all counters and closes the circuit
