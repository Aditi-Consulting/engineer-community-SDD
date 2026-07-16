# Task List — Time-Off Request & Approval (Java / Spring Boot)
**Feature:** 001-timeoff-request
**Plan ref:** `plan-java.md`
**Status:** Ready for implementation

Each task is independently reviewable. The agent implements one task at a time. A human reviews the output before the next task starts.

---

## Phase 0 — Scaffold

### TASK-JV-01 · Project scaffold & Maven POM
- Create `impl-java/pom.xml` using Spring Boot parent 3.3.x. Dependencies from plan section 8 (web, validation, test). Java 21. Package `com.aditi.timeoff`.
- Create the full directory tree from plan section 1.
- Create `TimeOffApplication.java` with `@SpringBootApplication` and empty `main`.
- Create `application.properties` with `server.port=8080` and `spring.application.name=timeoff-demo`.
- **Verify:** `mvn compile` exits 0. `mvn spring-boot:run` starts and logs "Started TimeOffApplication".

---

## Phase 1 — Domain model & exception types

### TASK-JV-02 · Domain model classes
- Implement `model/RequestStatus.java` enum: `PENDING, APPROVED, REJECTED, CANCELLED`.
- Implement `model/Employee.java`: `id (String)`, `name (String)`, `remainingBalanceDays (int)`. Standard constructor, getters, setters.
- Implement `model/TimeOffRequest.java`: all fields from plan section 2. Standard constructor, getters, setters.
- No JPA annotations — plain Java objects (POJO).
- **Verify:** `mvn compile` exits 0.

### TASK-JV-03 · DTOs and error response
- Implement inbound DTOs in `dto/`: `SubmitRequestDto`, `ApproveRequestDto`, `RejectRequestDto`, `CancelRequestDto`. Add Bean Validation annotations (`@NotBlank`, `@NotNull`) on required fields.
- Implement `dto/ErrorResponse.java`: `String error`, `String message`.
- **Verify:** `mvn compile` exits 0.

### TASK-JV-04 · Typed exception classes
- Implement in `exception/`: `ValidationException`, `BusinessRuleException`, `ConflictException`, `NotFoundException` — all extend `RuntimeException`, each takes a `message` String constructor.
- Implement `GlobalExceptionHandler.java` annotated `@RestControllerAdvice` mapping each exception to the correct HTTP status + `ErrorResponse` per plan section 7.
- **Verify:** `mvn compile` exits 0.

---

## Phase 2 — Working-day calculation

### TASK-JV-05 · `WorkingDayService` — implement
- Implement `service/WorkingDayService.java` annotated `@Service`.
- Public method `int countWorkingDays(LocalDate start, LocalDate end)` — counts Mon–Fri inclusive. Returns 0 if start > end. No public holidays (spec section 6).

### TASK-JV-06 · `WorkingDayServiceTest` — write tests
- Test cases in `test/.../WorkingDayServiceTest.java` (plain JUnit 5, no Spring context needed):
  - Single Monday → 1.
  - Monday–Friday → 5.
  - Thursday–Monday (spanning weekend) → 4.
  - Saturday alone → 0.
  - Sunday alone → 0.
  - start > end → 0.
  - Full week Mon–Sun → 5.
- Method names: `givenSingleMonday_whenCounted_thenReturnsOne()`, etc.
- **Verify:** `mvn test -pl . -Dtest=WorkingDayServiceTest` — all pass.

---

## Phase 3 — Repositories

### TASK-JV-07 · Repository interfaces
- Implement `repository/EmployeeRepository.java`: `Optional<Employee> findById(String id)`, `Employee save(Employee e)`, `List<Employee> findAll()`.
- Implement `repository/TimeOffRequestRepository.java`: `Optional<TimeOffRequest> findById(String id)`, `TimeOffRequest save(TimeOffRequest r)`, `List<TimeOffRequest> findByEmployeeId(String employeeId)`.
- Plain Java interfaces — no Spring Data, no JPA.

### TASK-JV-08 · In-memory repository implementations
- Implement `InMemoryEmployeeRepository.java` and `InMemoryTimeOffRequestRepository.java` using `ConcurrentHashMap<String, T>`.
- Annotate with `@Repository`.
- Seed data injected via `@PostConstruct` in a `DataSeeder` component (or `CommandLineRunner` in `TimeOffApplication`): EMP-001 Alice Johnson, EMP-002 Bob Martinez, EMP-003 Carol White (balance 20).
- `findByEmployeeId` returns results sorted by `submittedAt` ascending.
- **Verify:** `mvn compile` exits 0.

---

## Phase 4 — Service layer

### TASK-JV-09 · `TimeOffService` — submit request
- Implement `service/TimeOffService.java` annotated `@Service`. Inject `EmployeeRepository` and `TimeOffRequestRepository` via constructor.
- Implement `TimeOffRequest submitRequest(SubmitRequestDto dto)`:
  - Validate employee exists → `NotFoundException`.
  - Validate `startDate` is in the future → `BusinessRuleException`.
  - Validate `endDate >= startDate` → `ValidationException`.
  - Compute `workingDays` via `WorkingDayService`.
  - Validate `workingDays <= remainingBalanceDays` → `BusinessRuleException`.
  - Check for overlapping PENDING/APPROVED requests → `ConflictException`.
  - Create and save request in PENDING state with generated UUID id and `submittedAt = Instant.now()`.

### TASK-JV-10 · `TimeOffService` — approve / reject / cancel
- Implement `approveRequest(String requestId)`:
  - Fetch request → `NotFoundException` if absent.
  - Check `LEGAL_TRANSITIONS.get("PENDING:approve")` exists → `ConflictException` if not.
  - Reduce employee balance. Set status APPROVED. Set `decidedAt`.
- Implement `rejectRequest(String requestId, String reason)`:
  - Fetch → transition check → set REJECTED, `decidedAt`, `rejectionReason`. Balance unchanged.
- Implement `cancelRequest(String requestId)`:
  - Fetch → check `PENDING:cancel` or `APPROVED:cancel` legal → set CANCELLED.
  - If was APPROVED, restore employee balance.

### TASK-JV-11 · `TimeOffService` — list & balance
- Implement `listRequests(String employeeId)` — returns sorted requests + current balance; throws `NotFoundException` if employee absent.
- Implement `int getBalance(String employeeId)` — throws `NotFoundException` if absent.

### TASK-JV-12 · `TimeOffServiceTest` — unit tests
- Write `test/.../TimeOffServiceTest.java` using `@ExtendWith(MockitoExtension.class)`.
- Mock both repository interfaces with `@Mock`. Inject service with `@InjectMocks`.
- One test method per acceptance criterion AC-01-01 through AC-05-04.
- Method names follow `given<X>_when<Y>_then<Z>` convention.
- **Verify:** `mvn test -Dtest=TimeOffServiceTest` — all 18+ tests pass.

---

## Phase 5 — Controller

### TASK-JV-13 · `TimeOffController` — all endpoints
- Implement `controller/TimeOffController.java` annotated `@RestController @RequestMapping`.
- All 6 endpoints per plan section 3. Each method calls the service, returns `ResponseEntity<?>`.
- Controller contains no business logic — only DTO→service call→response mapping.
- `@Valid` on all `@RequestBody` DTOs so Bean Validation fires before service is called.
- **Verify:** `mvn spring-boot:run` starts. Hit `POST /requests` with curl — expect 201 or structured error.

---

## Phase 6 — Integration tests & final check

### TASK-JV-14 · `TimeOffControllerIntegrationTest`
- Write `test/.../TimeOffControllerIntegrationTest.java` annotated `@SpringBootTest(webEnvironment = RANDOM_PORT)`.
- Use `TestRestTemplate` or `MockMvc` (choose MockMvc with `@AutoConfigureMockMvc`).
- Cover: happy-path submit → approve, submit → reject, submit → cancel-pending, approve → cancel-approved, overlap rejection, insufficient balance, not-found on approve.
- Each test method resets repository state using `@BeforeEach` (re-seed or clear + re-seed).
- **Verify:** `mvn test -Dtest=TimeOffControllerIntegrationTest` — all pass.

### TASK-JV-15 · Final build verification & README
- Run `mvn verify` — compile + all tests + packaging must succeed.
- Write `impl-java/README.md`: what the service does, how to run (`mvn spring-boot:run`), how to test (`mvn test`), the 3 seed employees, endpoint list.
- **Final verify:** `mvn verify` green. Service starts on `:8080`. All endpoints respond.
