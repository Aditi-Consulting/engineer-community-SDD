# Task List — Time-Off Request & Approval (Python / FastAPI)
**Feature:** 001-timeoff-request
**Plan ref:** `plan-python.md`
**Status:** Ready for implementation

Each task is independently reviewable. The agent implements one task at a time. A human reviews the output before the next task starts.

---

## Phase 0 — Scaffold

### TASK-PY-01 · Project scaffold & dependencies
- Create `impl-python/` structure as specified in `plan-python.md` section 1.
- Create `requirements.txt` with pinned dependencies from plan section 8.
- Create `app/__init__.py`, `app/main.py` (FastAPI app factory, empty router list), `app/models/__init__.py`, `app/services/__init__.py`, `app/repositories/__init__.py`, `app/routers/__init__.py`.
- Create `tests/unit/__init__.py`, `tests/integration/__init__.py`.
- Create `pytest.ini` with `asyncio_mode = auto`.
- **Verify:** `pip install -r requirements.txt` exits 0. `uvicorn app.main:app` starts without error. `pytest tests/` collects 0 tests, exits 0.

---

## Phase 1 — Domain models & error types

### TASK-PY-02 · Domain models
- Implement `app/models/domain.py` exactly as specified in plan section 2.
- `RequestStatus` enum, `Employee` Pydantic model, `TimeOffRequest` Pydantic model.
- **Verify:** `python -c "from app.models.domain import Employee, TimeOffRequest, RequestStatus; print('ok')"` exits 0.

### TASK-PY-03 · Error models and constants
- Implement `app/models/errors.py`:
  - `ErrorCode` string enum: `VALIDATION_ERROR`, `BUSINESS_RULE_ERROR`, `CONFLICT_ERROR`, `NOT_FOUND_ERROR`.
  - `ErrorResponse` Pydantic model: `{ error: ErrorCode, message: str }`.
  - Typed exception classes: `ValidationError(Exception)`, `BusinessRuleError(Exception)`, `ConflictError(Exception)`, `NotFoundError(Exception)` — each carries a message string.
- **Verify:** import without error.

---

## Phase 2 — Working-day calculation

### TASK-PY-04 · `working_days.py` — implement
- Implement `count_working_days(start: date, end: date) -> int` in `app/services/working_days.py`.
- Counts Mon–Fri inclusive in [start, end]. Excludes Sat/Sun. Returns 0 if start > end.
- Pure function — no imports from other app modules.

### TASK-PY-05 · `test_working_days.py` — write tests
- Test cases (all in `tests/unit/test_working_days.py`):
  - Single Monday → 1 day.
  - Monday–Friday → 5 days.
  - Thursday–Monday (spanning a weekend) → 4 days (Thu, Fri, Mon — Sat/Sun excluded).
  - Saturday alone → 0 days.
  - Sunday alone → 0 days.
  - start > end → 0 days.
  - Full week Mon–Sun → 5 days.
- **Verify:** `pytest tests/unit/test_working_days.py -v` — all pass.

---

## Phase 3 — Repositories

### TASK-PY-06 · Repository abstract base classes
- Implement `app/repositories/base.py` with two abstract classes:
  - `EmployeeRepositoryBase`: `get(id) -> Employee | None`, `save(employee) -> Employee`, `all() -> list[Employee]`.
  - `TimeOffRequestRepositoryBase`: `get(id) -> TimeOffRequest | None`, `save(request) -> TimeOffRequest`, `list_by_employee(employee_id) -> list[TimeOffRequest]`.
- No implementation yet — interfaces only.

### TASK-PY-07 · In-memory repository implementations
- Implement `app/repositories/employee_repo.py` and `app/repositories/request_repo.py` as dict-backed implementations of the abstract bases.
- Seed data loaded at construction: EMP-001 Alice Johnson, EMP-002 Bob Martinez, EMP-003 Carol White (balance 20 each).
- `save()` upserts by id. `get()` returns `None` for missing keys. `list_by_employee()` returns requests sorted by `submitted_at` ascending.
- **Verify:** import and manual smoke test in a Python REPL.

---

## Phase 4 — Service layer

### TASK-PY-08 · `TimeOffService` — submit request
- Implement `submit_request(employee_id, start_date, end_date, reason) -> TimeOffRequest` in `app/services/timeoff_service.py`.
- Inject `EmployeeRepositoryBase` and `TimeOffRequestRepositoryBase` via constructor.
- Enforce: employee exists, start_date in future, end_date >= start_date, no overlap with PENDING/APPROVED, sufficient balance.
- Compute `working_days` via `count_working_days`. Assign UUID id. Set `submitted_at = utcnow()`. Status = PENDING.
- Raise typed errors for each rejection case (Article II).

### TASK-PY-09 · `TimeOffService` — approve / reject / cancel
- Implement `approve_request`, `reject_request`, `cancel_request` methods.
- All use the `_LEGAL_TRANSITIONS` map from plan section 4 — reject illegal transitions with `ConflictError`.
- `approve_request`: reduces employee balance by `working_days`. Sets `decided_at`.
- `reject_request`: no balance change. Sets `decided_at` and `rejection_reason`.
- `cancel_request`: if APPROVED, restores balance. If PENDING, no balance change.

### TASK-PY-10 · `TimeOffService` — list & balance
- Implement `list_requests(employee_id) -> (list[TimeOffRequest], int)` returning sorted requests and current balance.
- Implement `get_balance(employee_id) -> int`.
- Both raise `NotFoundError` if employee does not exist.

### TASK-PY-11 · Unit tests — service layer
- Write `tests/unit/test_timeoff_service.py`.
- Use `unittest.mock.Mock` for both repositories.
- One test method per acceptance criterion (AC-01-01 through AC-05-04).
- Name each test `test_<ac_id>_<description>`.
- **Verify:** `pytest tests/unit/test_timeoff_service.py -v` — all 18+ tests pass.

---

## Phase 5 — Router & exception handler

### TASK-PY-12 · Exception handler & router wiring
- Implement `GlobalExceptionHandler` as a set of FastAPI exception handlers in `app/main.py` (or a dedicated `app/exception_handlers.py`).
- Maps each typed error class to the correct HTTP status + `ErrorResponse`.
- Register `TimeOffRouter` in `app/main.py`.
- Inject concrete repository implementations into the service (use FastAPI dependency injection or module-level singletons for the demo).

### TASK-PY-13 · `TimeOffRouter` — all endpoints
- Implement all 6 endpoints in `app/routers/timeoff_router.py` per plan section 3.
- Routers call service methods only — no business logic.
- Pydantic request/response models defined in the router file (or a dedicated `app/models/api.py`).
- **Verify:** `uvicorn app.main:app --reload` starts. Hit `POST /requests` with curl — expect 201 or a structured error.

---

## Phase 6 — Integration tests & final check

### TASK-PY-14 · Integration tests
- Write `tests/integration/test_api.py` using `httpx.AsyncClient` with `transport=ASGITransport(app=app)`.
- Cover at least: happy-path submit → approve, submit → reject, submit → cancel-pending, approve → cancel-approved, overlap rejection, insufficient balance, not-found on approve.
- **Verify:** `pytest tests/ -v` — all tests pass, no warnings.

### TASK-PY-15 · Linting & README
- Run `ruff check . --fix` and `ruff format .` — zero violations.
- Write `impl-python/README.md`: what the service does, how to install, how to run, how to test, the 3 seed employees.
- **Final verify:** `pytest tests/ -v` green. `uvicorn app.main:app` starts. `ruff check .` clean.
