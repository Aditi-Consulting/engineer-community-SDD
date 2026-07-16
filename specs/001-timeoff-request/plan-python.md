# Technical Plan — Time-Off Request & Approval (Python / FastAPI)
**Feature:** 001-timeoff-request
**Stack:** Python 3.11+ · FastAPI · Uvicorn · pytest · httpx
**Derived from:** `specs/001-timeoff-request/spec.md` (no changes to spec required)
**Constitution check:** All articles satisfied — see notes inline.

---

## 1. Architecture

Strict three-layer layout. No layer imports across more than one level.

```
impl-python/
├── app/
│   ├── main.py                  # FastAPI app factory, router registration
│   ├── models/
│   │   ├── domain.py            # Pydantic domain models: Employee, TimeOffRequest, RequestStatus
│   │   └── errors.py            # Typed error response model + error code constants
│   ├── repositories/
│   │   ├── base.py              # Abstract base classes (interfaces)
│   │   ├── employee_repo.py     # In-memory EmployeeRepository
│   │   └── request_repo.py      # In-memory TimeOffRequestRepository
│   ├── services/
│   │   ├── working_days.py      # Pure working-day calculation (no I/O)
│   │   └── timeoff_service.py   # All business logic; depends on repo abstractions
│   └── routers/
│       └── timeoff_router.py    # HTTP endpoints; calls service only
├── tests/
│   ├── unit/
│   │   ├── test_working_days.py  # Pure function tests — no fixtures needed
│   │   └── test_timeoff_service.py  # Service tests with mocked repos
│   └── integration/
│       └── test_api.py          # Full HTTP tests via httpx.AsyncClient + in-process app
├── requirements.txt
└── README.md
```

**Constitution Article I check:** routers → service → repositories. No layer skips. ✓

---

## 2. Data model (Python)

```python
# models/domain.py
from enum import Enum
from datetime import date, datetime
from pydantic import BaseModel

class RequestStatus(str, Enum):
    PENDING   = "PENDING"
    APPROVED  = "APPROVED"
    REJECTED  = "REJECTED"
    CANCELLED = "CANCELLED"

class Employee(BaseModel):
    id: str
    name: str
    annual_balance_days: int = 20

class TimeOffRequest(BaseModel):
    id: str
    employee_id: str
    start_date: date
    end_date: date
    working_days: int          # computed at submission, stored
    reason: str
    status: RequestStatus = RequestStatus.PENDING
    submitted_at: datetime
    decided_at: datetime | None = None
    rejection_reason: str | None = None
```

---

## 3. API contract

All responses on error: `{ "error": "<CODE>", "message": "<human text>" }` — Article II.

### POST `/requests`
Submit a time-off request.

**Request body:**
```json
{ "employee_id": "string", "start_date": "YYYY-MM-DD", "end_date": "YYYY-MM-DD", "reason": "string" }
```
**201 Created:** `{ "request_id": "string", "status": "PENDING", "working_days": int }`
**400:** VALIDATION_ERROR — missing/malformed fields
**422:** BUSINESS_RULE_ERROR — date in past, end < start, insufficient balance
**409:** CONFLICT_ERROR — overlapping request

### POST `/requests/{request_id}/approve`
Approve a pending request.

**Request body:**
```json
{ "manager_id": "string" }
```
**200 OK:** `{ "request_id": "string", "status": "APPROVED", "remaining_balance": int }`
**404:** NOT_FOUND_ERROR
**409:** CONFLICT_ERROR — not in PENDING state

### POST `/requests/{request_id}/reject`
Reject a pending request.

**Request body:**
```json
{ "manager_id": "string", "reason": "string" }
```
**200 OK:** `{ "request_id": "string", "status": "REJECTED" }`
**404:** NOT_FOUND_ERROR
**409:** CONFLICT_ERROR

### POST `/requests/{request_id}/cancel`
Cancel a pending or approved request.

**Request body:**
```json
{ "employee_id": "string" }
```
**200 OK:** `{ "request_id": "string", "status": "CANCELLED", "balance_restored": int }`
**404:** NOT_FOUND_ERROR
**409:** CONFLICT_ERROR

### GET `/employees/{employee_id}/requests`
List all requests for an employee, ordered by `submitted_at` ascending.

**200 OK:** `{ "employee_id": "string", "requests": [...], "remaining_balance": int }`
**404:** NOT_FOUND_ERROR

### GET `/employees/{employee_id}/balance`
Get current remaining balance.

**200 OK:** `{ "employee_id": "string", "remaining_balance": int }`
**404:** NOT_FOUND_ERROR

---

## 4. State-transition enforcement

`timeoff_service.py` owns a `_LEGAL_TRANSITIONS` map:

```python
_LEGAL_TRANSITIONS = {
    (RequestStatus.PENDING, "approve"):   RequestStatus.APPROVED,
    (RequestStatus.PENDING, "reject"):    RequestStatus.REJECTED,
    (RequestStatus.PENDING, "cancel"):    RequestStatus.CANCELLED,
    (RequestStatus.APPROVED, "cancel"):   RequestStatus.CANCELLED,
}
```

Any transition not in this map raises a typed `ConflictError` before any mutation occurs. ✓ Article IV.

---

## 5. Working-day calculation

Pure function in `services/working_days.py`. Takes two `date` objects, returns `int`. No I/O, no side effects — independently testable. Excludes Saturday/Sunday; no public holidays (per spec section 6).

```python
def count_working_days(start: date, end: date) -> int:
    # returns number of Mon–Fri days inclusive in [start, end]
    ...
```

---

## 6. In-memory repositories

Both repositories are plain `dict` stores keyed by id. They implement the abstract base classes so the service depends only on the interfaces (testable with mocks, swappable for real stores later).

Seed data: 3 employees pre-loaded at startup so the demo doesn't need a setup call.

```
EMP-001  Alice Johnson   balance: 20
EMP-002  Bob Martinez    balance: 20
EMP-003  Carol White     balance: 20
```

---

## 7. Error handling

A single FastAPI exception handler catches typed domain exceptions (`ValidationError`, `BusinessRuleError`, `ConflictError`, `NotFoundError`) and maps them to the structured error response. No raw Python exceptions reach the client. ✓ Article II.

---

## 8. Dependencies

```
fastapi>=0.111
uvicorn[standard]>=0.29
pydantic>=2.7
pytest>=8
pytest-asyncio>=0.23
httpx>=0.27
ruff>=0.4          # linting + formatting (Article V)
```

---

## 9. Test plan

Every acceptance criterion in `spec.md` maps to a named test. ✓ Article III.

| Test file | Covers |
|-----------|--------|
| `test_working_days.py` | Weekday math, boundary cases, cross-weekend ranges |
| `test_timeoff_service.py` | All AC-01 through AC-05 at service layer (mocked repos) |
| `test_api.py` | Representative AC subset end-to-end via HTTP |

Naming convention: `test_<ac_id>_<description>` e.g. `test_ac_01_02_rejected_when_end_before_start`.

---

## 10. How to run

```bash
cd impl-python
pip install -r requirements.txt
uvicorn app.main:app --reload        # dev server on :8000
pytest tests/ -v                     # full test suite
```
