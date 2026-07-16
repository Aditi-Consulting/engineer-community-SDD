# Time-Off Request & Approval — Python / FastAPI

SDD demo for Aditi Backend Engineers Community Tech Talk #1.
Implements feature `001-timeoff-request` from the shared `specs/` spec.

## Seed employees

| ID | Name | Starting balance |
|----|------|-----------------|
| EMP-001 | Alice Johnson | 20 days |
| EMP-002 | Bob Martinez | 20 days |
| EMP-003 | Carol White | 20 days |

## Install & run

```bash
pip install -r requirements.txt
uvicorn app.main:app --reload
# API available at http://localhost:8000
```

## Test

```bash
pytest tests/ -v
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
curl -s -X POST http://localhost:8000/requests \
  -H "Content-Type: application/json" \
  -d '{"employee_id":"EMP-001","start_date":"2026-08-03","end_date":"2026-08-07","reason":"Holiday"}'

# Approve (use the request_id from the submit response)
curl -s -X POST http://localhost:8000/requests/<request_id>/approve \
  -H "Content-Type: application/json" \
  -d '{"manager_id":"MGR-001"}'

# Check balance
curl -s http://localhost:8000/employees/EMP-001/balance
```
