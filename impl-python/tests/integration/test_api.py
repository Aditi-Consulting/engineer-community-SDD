"""
Integration tests — full HTTP path through the live FastAPI app.
Uses httpx.AsyncClient with ASGITransport (no real server needed).

Each test gets a fresh pair of in-memory repositories via FastAPI dependency_overrides,
so tests are fully isolated and order-independent (Article III of the constitution).
"""
import pytest
from httpx import ASGITransport, AsyncClient

from app.main import app
from app.repositories.employee_repo import (
    InMemoryEmployeeRepository,
    InMemoryTimeOffRequestRepository,
)
from app.routers.timeoff_router import get_service
from app.services.timeoff_service import TimeOffService


@pytest.fixture(autouse=True)
def isolate_repos():
    """
    Override the DI provider before each test with a single stable service
    instance so all endpoint calls within a test share the same store.
    Restored to default after each test.
    """
    service_instance = TimeOffService(
        InMemoryEmployeeRepository(),
        InMemoryTimeOffRequestRepository(),
    )
    app.dependency_overrides[get_service] = lambda: service_instance
    yield
    app.dependency_overrides.clear()


@pytest.fixture
async def client():
    async with AsyncClient(transport=ASGITransport(app=app), base_url="http://test") as c:
        yield c


SUBMIT_EMP001 = {
    "employee_id": "EMP-001",
    "start_date": "2026-08-03",
    "end_date": "2026-08-07",
    "reason": "Summer holiday",
}


async def test_happy_path_submit_returns_201(client):
    response = await client.post("/requests", json=SUBMIT_EMP001)
    assert response.status_code == 201
    body = response.json()
    assert body["status"] == "PENDING"
    assert body["working_days"] == 5


async def test_happy_path_submit_then_approve(client):
    submit = await client.post("/requests", json=SUBMIT_EMP001)
    assert submit.status_code == 201, submit.json()
    request_id = submit.json()["request_id"]

    approve = await client.post(
        f"/requests/{request_id}/approve",
        json={"manager_id": "MGR-001"},
    )
    assert approve.status_code == 200
    assert approve.json()["status"] == "APPROVED"
    assert approve.json()["remaining_balance"] == 15


async def test_happy_path_submit_then_reject(client):
    submit = await client.post("/requests", json=SUBMIT_EMP001)
    assert submit.status_code == 201, submit.json()
    request_id = submit.json()["request_id"]

    reject = await client.post(
        f"/requests/{request_id}/reject",
        json={"manager_id": "MGR-001", "reason": "Busy sprint"},
    )
    assert reject.status_code == 200
    assert reject.json()["status"] == "REJECTED"


async def test_cancel_pending_does_not_restore_balance(client):
    submit = await client.post("/requests", json=SUBMIT_EMP001)
    assert submit.status_code == 201, submit.json()
    request_id = submit.json()["request_id"]

    cancel = await client.post(
        f"/requests/{request_id}/cancel",
        json={"employee_id": "EMP-001"},
    )
    assert cancel.status_code == 200
    assert cancel.json()["balance_restored"] == 0


async def test_cancel_approved_restores_balance(client):
    submit = await client.post("/requests", json=SUBMIT_EMP001)
    assert submit.status_code == 201, submit.json()
    request_id = submit.json()["request_id"]

    await client.post(f"/requests/{request_id}/approve", json={"manager_id": "MGR-001"})

    cancel = await client.post(
        f"/requests/{request_id}/cancel",
        json={"employee_id": "EMP-001"},
    )
    assert cancel.status_code == 200
    assert cancel.json()["balance_restored"] == 5


async def test_overlap_returns_409(client):
    first = await client.post("/requests", json=SUBMIT_EMP001)
    assert first.status_code == 201, first.json()

    second = await client.post("/requests", json=SUBMIT_EMP001)
    assert second.status_code == 409
    assert second.json()["error"] == "CONFLICT_ERROR"


async def test_insufficient_balance_returns_422(client):
    payload = {
        "employee_id": "EMP-003",
        "start_date": "2026-09-07",
        "end_date": "2026-10-09",   # 23 working days — exceeds 20-day balance
        "reason": "Long leave",
    }
    response = await client.post("/requests", json=payload)
    assert response.status_code == 422
    assert response.json()["error"] == "BUSINESS_RULE_ERROR"


async def test_approve_nonexistent_request_returns_404(client):
    response = await client.post(
        "/requests/DOES-NOT-EXIST/approve",
        json={"manager_id": "MGR-001"},
    )
    assert response.status_code == 404
    assert response.json()["error"] == "NOT_FOUND_ERROR"


async def test_get_balance_returns_correct_value(client):
    response = await client.get("/employees/EMP-002/balance")
    assert response.status_code == 200
    assert response.json()["remaining_balance"] == 20


async def test_get_balance_unknown_employee_returns_404(client):
    response = await client.get("/employees/GHOST/balance")
    assert response.status_code == 404
    assert response.json()["error"] == "NOT_FOUND_ERROR"
