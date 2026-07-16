# Feature Specification — Time-Off Request & Approval
**Feature number:** 001
**Branch:** `001-timeoff-request`
**Status:** Approved — ready for planning
**Last reviewed:** 2026-07-16

---

## 1. Problem statement

Teams manage time-off requests through chat threads, spreadsheets, or verbal agreements. There is no single record of who has requested what, no automatic balance tracking, and no structured approval trail. Mistakes surface late: two people discover they both have the same week off only when the sprint starts, or a balance error appears on a paycheck.

We need a lightweight service that captures intent (the request), enforces rules (balance, overlaps), and records decisions (approve / reject) — so the state of every employee's time-off is unambiguous at any point.

---

## 2. Actors

| Actor | Description |
|-------|-------------|
| **Employee** | Submits time-off requests and views their own requests and balance. |
| **Manager** | Reviews pending requests and issues approve or reject decisions. |

There is no authentication. Employee and manager identity is passed as input. This is a demo service, not a production auth system.

---

## 3. Annual balance

- Each employee starts with an **annual balance of 20 working days**.
- Balance is **reduced when a request is APPROVED**, not when it is submitted.
- Balance is **restored when an APPROVED request is CANCELLED**.
- A REJECTED or CANCELLED-while-PENDING request has no effect on balance.
- Balance is tracked per employee and is always a non-negative integer.

---

## 4. Request lifecycle

```
         submit
PENDING ─────────┐
   │              │  (initial state on submission)
   │ approve      │ reject
   ▼              ▼
APPROVED       REJECTED   (terminal — cannot transition further)
   │
   │ cancel
   ▼
CANCELLED       (also reachable from PENDING via cancel)
```

Legal transitions:

| From | To | Triggered by |
|------|----|--------------|
| — | PENDING | Employee submits request |
| PENDING | APPROVED | Manager approves |
| PENDING | REJECTED | Manager rejects |
| PENDING | CANCELLED | Employee cancels |
| APPROVED | CANCELLED | Employee cancels |

Any other transition (e.g. approving an already-approved request, rejecting a cancelled request) must be rejected with a conflict error.

---

## 5. User stories & acceptance criteria

### US-01 — Submit a time-off request

**As an** employee,
**I want to** submit a time-off request with a date range and reason,
**so that** my manager can review and decide.

**Acceptance criteria:**

| ID | Criterion |
|----|-----------|
| AC-01-01 | Given valid input, when submitted, then a request is created in PENDING state and the request id is returned. |
| AC-01-02 | Given an end date that precedes the start date, when submitted, then the request is rejected with a validation error. |
| AC-01-03 | Given a start date that is today or in the past, when submitted, then the request is rejected with a validation error. |
| AC-01-04 | Given a date range that overlaps any PENDING or APPROVED request for the same employee, when submitted, then the request is rejected with a conflict error. |
| AC-01-05 | Given a date range whose working-day count exceeds the employee's remaining balance, when submitted, then the request is rejected with a business-rule error. |
| AC-01-06 | Given a missing required field (employee id, start date, end date), when submitted, then the request is rejected with a validation error naming the missing field. |

---

### US-02 — Approve a request

**As a** manager,
**I want to** approve a pending time-off request,
**so that** the employee's time off is confirmed and their balance is updated.

**Acceptance criteria:**

| ID | Criterion |
|----|-----------|
| AC-02-01 | Given a PENDING request, when approved, then its state becomes APPROVED and the employee's balance is reduced by the number of working days in the range. |
| AC-02-02 | Given a request that is not PENDING (APPROVED, REJECTED, or CANCELLED), when a manager attempts to approve it, then the operation is rejected with a conflict error. |
| AC-02-03 | Given a non-existent request id, when a manager attempts to approve it, then the operation is rejected with a not-found error. |

---

### US-03 — Reject a request

**As a** manager,
**I want to** reject a pending time-off request with a reason,
**so that** the employee is informed and their balance is unaffected.

**Acceptance criteria:**

| ID | Criterion |
|----|-----------|
| AC-03-01 | Given a PENDING request, when rejected, then its state becomes REJECTED and the employee's balance is unchanged. |
| AC-03-02 | Given a request that is not PENDING, when a manager attempts to reject it, then the operation is rejected with a conflict error. |
| AC-03-03 | Given a non-existent request id, when a manager attempts to reject it, then the operation is rejected with a not-found error. |

---

### US-04 — Cancel a request

**As an** employee,
**I want to** cancel one of my own requests,
**so that** I can change my plans and, if it was approved, restore my balance.

**Acceptance criteria:**

| ID | Criterion |
|----|-----------|
| AC-04-01 | Given a PENDING request, when cancelled, then its state becomes CANCELLED and the employee's balance is unchanged. |
| AC-04-02 | Given an APPROVED request, when cancelled, then its state becomes CANCELLED and the employee's balance is restored by the number of working days in the range. |
| AC-04-03 | Given a REJECTED or already CANCELLED request, when an employee attempts to cancel it, then the operation is rejected with a conflict error. |
| AC-04-04 | Given a non-existent request id, when an employee attempts to cancel it, then the operation is rejected with a not-found error. |

---

### US-05 — View requests and balance

**As an** employee or manager,
**I want to** list all requests for a given employee and see their remaining balance,
**so that** the state of their time-off is always visible.

**Acceptance criteria:**

| ID | Criterion |
|----|-----------|
| AC-05-01 | Given an employee with requests, when their requests are listed, then all requests are returned in chronological order by submission date. |
| AC-05-02 | Given an employee with no requests, when their requests are listed, then an empty list and their full starting balance are returned. |
| AC-05-03 | Given an employee id, when their balance is queried, then the current remaining balance is returned. |
| AC-05-04 | Given a non-existent employee id, when their balance is queried, then a not-found error is returned. |

---

## 6. Working-day calculation rule

For this demo, working days = calendar days excluding weekends (Saturday, Sunday).
Public holidays are **not** considered (keep it simple and deterministic).
The count is inclusive of both `start_date` and `end_date`.

Example: Monday 2026-07-20 to Friday 2026-07-24 = 5 working days.
Example: Thursday 2026-07-16 to Monday 2026-07-20 = 3 working days (Thu, Fri, Mon — Sat/Sun excluded).

---

## 7. Data model (logical — no implementation detail)

**Employee**
- id (identifier)
- name
- annual_balance_days (starts at 20)

**TimeOffRequest**
- id (identifier)
- employee_id
- start_date
- end_date
- working_days (computed at submission; stored)
- reason
- status: PENDING | APPROVED | REJECTED | CANCELLED
- submitted_at
- decided_at (set when status moves to APPROVED or REJECTED)
- rejection_reason (set when status moves to REJECTED)

---

## 8. Explicit out-of-scope

These are **not** part of this feature and must not appear in any plan or task:

- Authentication or authorisation.
- Persistent database (use in-memory stores).
- Notifications.
- UI of any kind.
- Public-holiday calendars.
- Multi-tenancy or teams.
