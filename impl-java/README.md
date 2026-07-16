# Time-Off Request & Approval — Java / Spring Boot

SDD demo for Aditi Backend Engineers Community Tech Talk #1.
Implements feature `001-timeoff-request` from the shared `specs/` spec.
Same spec as the Python implementation — different stack, identical intent.

## Seed employees

| ID | Name | Starting balance |
|----|------|-----------------|
| EMP-001 | Alice Johnson | 20 days |
| EMP-002 | Bob Martinez | 20 days |
| EMP-003 | Carol White | 20 days |

## Run

```bash
mvn spring-boot:run
# API available at http://localhost:8080
```

## Test

```bash
mvn test
```

## Endpoints

| Method | Path | Description |
|--------|------|-------------|
| POST | `/requests` | Submit a time-off request |
| POST | `/requests/{id}/approve` | Approve a pending request |
| POST | `/requests/{id}/reject` | Reject a pending request |
| POST | `/requests/{id}/cancel` | Cancel a pending or approved request |
| GET | `/employees/{id}/requests` | List all requests for an employee |
| GET | `/employees/{id}/balance` | Get an employee's remaining balance |

## Quick demo curl

```bash
# Submit
curl -s -X POST http://localhost:8080/requests \
  -H "Content-Type: application/json" \
  -d '{"employeeId":"EMP-001","startDate":"2026-08-03","endDate":"2026-08-07","reason":"Holiday"}'

# Approve (use the requestId from the submit response)
curl -s -X POST http://localhost:8080/requests/<requestId>/approve \
  -H "Content-Type: application/json" \
  -d '{"managerId":"MGR-001"}'

# Check balance
curl -s http://localhost:8080/employees/EMP-001/balance
```

## Note on JSON field naming

Python uses `snake_case`; Java uses `camelCase`. Both are idiomatic for their stack.
The spec is silent on casing — this is a plan-level decision documented in `plan-java.md`.
