# Technical Plan — Time-Off Request & Approval (Java / Spring Boot)
**Feature:** 001-timeoff-request
**Stack:** Java 21 · Spring Boot 3.3 · Maven · JUnit 5 · Spring Boot Test
**Derived from:** `specs/001-timeoff-request/spec.md` (same spec, no changes)
**Constitution check:** All articles satisfied — see notes inline.

---

## 1. Architecture

Strict three-layer layout matching the constitution. Spring dependency injection wires the layers together; no layer holds a reference two levels away.

```
impl-java/
└── src/
    ├── main/java/com/aditi/timeoff/
    │   ├── TimeOffApplication.java        # Spring Boot entry point + seed data
    │   ├── model/
    │   │   ├── Employee.java              # Domain entity
    │   │   ├── TimeOffRequest.java        # Domain entity
    │   │   └── RequestStatus.java         # Enum: PENDING, APPROVED, REJECTED, CANCELLED
    │   ├── dto/
    │   │   ├── SubmitRequestDto.java      # Inbound: submit
    │   │   ├── ApproveRequestDto.java     # Inbound: approve
    │   │   ├── RejectRequestDto.java      # Inbound: reject
    │   │   ├── CancelRequestDto.java      # Inbound: cancel
    │   │   └── ErrorResponse.java        # Outbound: structured error
    │   ├── exception/
    │   │   ├── ValidationException.java
    │   │   ├── BusinessRuleException.java
    │   │   ├── ConflictException.java
    │   │   ├── NotFoundException.java
    │   │   └── GlobalExceptionHandler.java  # @RestControllerAdvice
    │   ├── repository/
    │   │   ├── EmployeeRepository.java    # Interface
    │   │   ├── TimeOffRequestRepository.java  # Interface
    │   │   ├── InMemoryEmployeeRepository.java
    │   │   └── InMemoryTimeOffRequestRepository.java
    │   ├── service/
    │   │   ├── WorkingDayService.java     # Pure calculation, no I/O
    │   │   └── TimeOffService.java        # All business logic
    │   └── controller/
    │       └── TimeOffController.java     # REST endpoints, delegates to service
    ├── main/resources/
    │   └── application.properties
    └── test/java/com/aditi/timeoff/
        ├── service/
        │   └── TimeOffServiceTest.java    # Unit: mocked repositories (Mockito)
        ├── service/
        │   └── WorkingDayServiceTest.java # Unit: pure function
        └── controller/
            └── TimeOffControllerIntegrationTest.java  # @SpringBootTest full HTTP
```

**Constitution Article I check:** Controller → Service → Repository (interfaces). No layer skips. ✓

---

## 2. Data model (Java)

```java
// model/RequestStatus.java
public enum RequestStatus { PENDING, APPROVED, REJECTED, CANCELLED }

// model/Employee.java
public class Employee {
    private String id;
    private String name;
    private int remainingBalanceDays;  // starts at 20, mutated on approve/cancel
}

// model/TimeOffRequest.java
public class TimeOffRequest {
    private String id;
    private String employeeId;
    private LocalDate startDate;
    private LocalDate endDate;
    private int workingDays;           // computed at submission, stored
    private String reason;
    private RequestStatus status;
    private Instant submittedAt;
    private Instant decidedAt;         // nullable
    private String rejectionReason;    // nullable
}
```

---

## 3. API contract

Identical semantics to the Python plan — same spec, same contract. All error responses: `{ "error": "<CODE>", "message": "<human text>" }`.

### POST `/requests`
**201 Created:** `{ "requestId": "string", "status": "PENDING", "workingDays": int }`
**400 / 422 / 409** as per spec section 5.

### POST `/requests/{requestId}/approve`
**200 OK:** `{ "requestId": "string", "status": "APPROVED", "remainingBalance": int }`

### POST `/requests/{requestId}/reject`
**200 OK:** `{ "requestId": "string", "status": "REJECTED" }`

### POST `/requests/{requestId}/cancel`
**200 OK:** `{ "requestId": "string", "status": "CANCELLED", "balanceRestored": int }`

### GET `/employees/{employeeId}/requests`
**200 OK:** `{ "employeeId": "string", "requests": [...], "remainingBalance": int }`

### GET `/employees/{employeeId}/balance`
**200 OK:** `{ "employeeId": "string", "remainingBalance": int }`

> Note: JSON field names use camelCase (Java convention). The spec is silent on casing — this is a plan-level decision. ✓

---

## 4. State-transition enforcement

`TimeOffService` uses a `Map<String, RequestStatus>` keyed on `"<CURRENT_STATUS>:<action>"`:

```java
private static final Map<String, RequestStatus> LEGAL_TRANSITIONS = Map.of(
    "PENDING:approve",  RequestStatus.APPROVED,
    "PENDING:reject",   RequestStatus.REJECTED,
    "PENDING:cancel",   RequestStatus.CANCELLED,
    "APPROVED:cancel",  RequestStatus.CANCELLED
);
```

Any key not present throws `ConflictException` before any mutation. ✓ Article IV.

---

## 5. Working-day calculation

Pure static method in `WorkingDayService`:

```java
public int countWorkingDays(LocalDate start, LocalDate end) {
    // counts Mon–Fri inclusive in [start, end]
    // no public holidays per spec section 6
}
```

No Spring beans involved — testable as a plain Java class. ✓ Article III.

---

## 6. In-memory repositories

Both interfaces extend nothing Spring-specific — they are plain Java interfaces. Implementations use `ConcurrentHashMap` so they're thread-safe under load. Keyed by entity id (String UUID).

Seed data (loaded in `TimeOffApplication.java` via `CommandLineRunner`):

```
EMP-001  Alice Johnson   balance: 20
EMP-002  Bob Martinez    balance: 20
EMP-003  Carol White     balance: 20
```

Same employees as the Python implementation — the demo looks consistent across stacks.

---

## 7. Exception handling

`GlobalExceptionHandler` annotated `@RestControllerAdvice` catches typed domain exceptions and maps them to `ErrorResponse` with the correct HTTP status. No `Exception` leaks to the client. ✓ Article II.

| Exception | HTTP status | Error code |
|-----------|-------------|------------|
| ValidationException | 400 | VALIDATION_ERROR |
| BusinessRuleException | 422 | BUSINESS_RULE_ERROR |
| ConflictException | 409 | CONFLICT_ERROR |
| NotFoundException | 404 | NOT_FOUND_ERROR |

---

## 8. Maven dependencies

```xml
<dependencies>
  <dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-web</artifactId>
  </dependency>
  <dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-validation</artifactId>
  </dependency>
  <dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-test</artifactId>
    <scope>test</scope>
    <!-- includes JUnit 5 + Mockito + AssertJ -->
  </dependency>
</dependencies>
<!-- Spring Boot parent: 3.3.x -->
```

No JPA, no H2, no database dependency — in-memory plain Java maps only (simpler for the demo).

---

## 9. Test plan

Every acceptance criterion maps to a named test method. ✓ Article III.

| Test class | Covers |
|-----------|--------|
| `WorkingDayServiceTest` | Weekday math, boundaries, cross-weekend ranges |
| `TimeOffServiceTest` | All AC-01 through AC-05 at service layer (Mockito mocks) |
| `TimeOffControllerIntegrationTest` | Representative AC subset end-to-end via MockMvc |

Naming convention: `givenX_whenY_thenZ` matching the AC structure e.g. `givenEndDateBeforeStart_whenSubmitted_thenValidationError`.

---

## 10. How to run

```bash
cd impl-java
mvn spring-boot:run          # dev server on :8080
mvn test                     # full test suite
```
