"""
Service-layer unit tests. One test per acceptance criterion.
Repositories are mocked — no FastAPI app or HTTP involved.
Naming: test_<ac_id>_<description>
"""
from datetime import date, datetime, timezone
from unittest.mock import MagicMock, patch

import pytest

from app.models.domain import Employee, RequestStatus, TimeOffRequest
from app.models.errors import BusinessRuleError, ConflictError, NotFoundError, ValidationError
from app.services.timeoff_service import TimeOffService

FUTURE_START = date(2026, 8, 3)   # Monday
FUTURE_END   = date(2026, 8, 7)   # Friday — 5 working days
ALICE = Employee(id="EMP-001", name="Alice Johnson", remaining_balance_days=20)


def _make_service(employee=None, requests=None):
    emp_repo = MagicMock()
    req_repo = MagicMock()
    emp_repo.get.return_value = employee or ALICE
    req_repo.list_by_employee.return_value = requests or []
    req_repo.save.side_effect = lambda r: r
    emp_repo.save.side_effect = lambda e: e
    return TimeOffService(emp_repo, req_repo), emp_repo, req_repo


def _pending_request(**kwargs) -> TimeOffRequest:
    defaults = dict(
        id="REQ-001",
        employee_id="EMP-001",
        start_date=FUTURE_START,
        end_date=FUTURE_END,
        working_days=5,
        reason="Holiday",
        status=RequestStatus.PENDING,
        submitted_at=datetime.now(tz=timezone.utc),
    )
    defaults.update(kwargs)
    return TimeOffRequest(**defaults)


# ============================================================== US-01 Submit

@patch("app.services.timeoff_service.datetime")
def test_ac_01_01_submit_valid_request_returns_pending(mock_dt):
    mock_dt.now.return_value = datetime(2026, 7, 16, tzinfo=timezone.utc)
    svc, _, _ = _make_service()
    result = svc.submit_request("EMP-001", FUTURE_START, FUTURE_END, "Holiday")
    assert result.status == RequestStatus.PENDING
    assert result.working_days == 5


@patch("app.services.timeoff_service.datetime")
def test_ac_01_02_rejected_when_end_date_before_start_date(mock_dt):
    mock_dt.now.return_value = datetime(2026, 7, 16, tzinfo=timezone.utc)
    svc, _, _ = _make_service()
    with pytest.raises(ValidationError):
        svc.submit_request("EMP-001", FUTURE_END, FUTURE_START, "Holiday")


@patch("app.services.timeoff_service.datetime")
def test_ac_01_03_rejected_when_start_date_is_today_or_past(mock_dt):
    mock_dt.now.return_value = datetime(2026, 7, 16, tzinfo=timezone.utc)
    svc, _, _ = _make_service()
    with pytest.raises(BusinessRuleError):
        svc.submit_request("EMP-001", date(2026, 7, 16), date(2026, 7, 20), "Holiday")


@patch("app.services.timeoff_service.datetime")
def test_ac_01_04_rejected_when_dates_overlap_existing_pending_request(mock_dt):
    mock_dt.now.return_value = datetime(2026, 7, 16, tzinfo=timezone.utc)
    existing = _pending_request(start_date=FUTURE_START, end_date=FUTURE_END)
    svc, _, _ = _make_service(requests=[existing])
    with pytest.raises(ConflictError):
        svc.submit_request("EMP-001", FUTURE_START, FUTURE_END, "Holiday")


@patch("app.services.timeoff_service.datetime")
def test_ac_01_05_rejected_when_requested_days_exceed_balance(mock_dt):
    mock_dt.now.return_value = datetime(2026, 7, 16, tzinfo=timezone.utc)
    low_balance_employee = Employee(id="EMP-001", name="Alice", remaining_balance_days=2)
    svc, _, _ = _make_service(employee=low_balance_employee)
    with pytest.raises(BusinessRuleError):
        svc.submit_request("EMP-001", FUTURE_START, FUTURE_END, "Holiday")


def test_ac_01_06_rejected_when_employee_does_not_exist():
    svc, emp_repo, _ = _make_service()
    emp_repo.get.return_value = None
    with pytest.raises(NotFoundError):
        svc.submit_request("UNKNOWN", FUTURE_START, FUTURE_END, "Holiday")


# ============================================================== US-02 Approve

def test_ac_02_01_approve_pending_request_reduces_balance():
    req = _pending_request()
    svc, emp_repo, req_repo = _make_service()
    req_repo.get.return_value = req
    result, remaining = svc.approve_request("REQ-001")
    assert result.status == RequestStatus.APPROVED
    assert remaining == 15  # 20 - 5 working days


def test_ac_02_02_cannot_approve_non_pending_request():
    req = _pending_request(status=RequestStatus.APPROVED)
    svc, _, req_repo = _make_service()
    req_repo.get.return_value = req
    with pytest.raises(ConflictError):
        svc.approve_request("REQ-001")


def test_ac_02_03_approve_nonexistent_request_raises_not_found():
    svc, _, req_repo = _make_service()
    req_repo.get.return_value = None
    with pytest.raises(NotFoundError):
        svc.approve_request("MISSING")


# ============================================================== US-03 Reject

def test_ac_03_01_reject_pending_request_leaves_balance_unchanged():
    req = _pending_request()
    svc, emp_repo, req_repo = _make_service()
    req_repo.get.return_value = req
    result = svc.reject_request("REQ-001", "Busy period")
    assert result.status == RequestStatus.REJECTED
    emp_repo.save.assert_not_called()


def test_ac_03_02_cannot_reject_non_pending_request():
    req = _pending_request(status=RequestStatus.CANCELLED)
    svc, _, req_repo = _make_service()
    req_repo.get.return_value = req
    with pytest.raises(ConflictError):
        svc.reject_request("REQ-001", "Too late")


def test_ac_03_03_reject_nonexistent_request_raises_not_found():
    svc, _, req_repo = _make_service()
    req_repo.get.return_value = None
    with pytest.raises(NotFoundError):
        svc.reject_request("MISSING", "n/a")


# ============================================================== US-04 Cancel

def test_ac_04_01_cancel_pending_request_leaves_balance_unchanged():
    req = _pending_request()
    svc, emp_repo, req_repo = _make_service()
    req_repo.get.return_value = req
    result, restored = svc.cancel_request("REQ-001")
    assert result.status == RequestStatus.CANCELLED
    assert restored == 0
    emp_repo.save.assert_not_called()


def test_ac_04_02_cancel_approved_request_restores_balance():
    req = _pending_request(status=RequestStatus.APPROVED)
    svc, emp_repo, req_repo = _make_service()
    req_repo.get.return_value = req
    result, restored = svc.cancel_request("REQ-001")
    assert result.status == RequestStatus.CANCELLED
    assert restored == 5
    emp_repo.save.assert_called_once()


def test_ac_04_03_cannot_cancel_rejected_request():
    req = _pending_request(status=RequestStatus.REJECTED)
    svc, _, req_repo = _make_service()
    req_repo.get.return_value = req
    with pytest.raises(ConflictError):
        svc.cancel_request("REQ-001")


def test_ac_04_04_cancel_nonexistent_request_raises_not_found():
    svc, _, req_repo = _make_service()
    req_repo.get.return_value = None
    with pytest.raises(NotFoundError):
        svc.cancel_request("MISSING")


# ============================================================== US-05 List & Balance

def test_ac_05_01_list_requests_returns_sorted_by_submitted_at():
    r1 = _pending_request(id="R1", submitted_at=datetime(2026, 8, 1, tzinfo=timezone.utc))
    r2 = _pending_request(id="R2", submitted_at=datetime(2026, 8, 2, tzinfo=timezone.utc))
    svc, _, req_repo = _make_service(requests=[r2, r1])
    req_repo.list_by_employee.return_value = [r1, r2]
    requests, _ = svc.list_requests("EMP-001")
    assert [r.id for r in requests] == ["R1", "R2"]


def test_ac_05_02_list_requests_empty_employee_returns_full_balance():
    svc, _, req_repo = _make_service(requests=[])
    req_repo.list_by_employee.return_value = []
    requests, balance = svc.list_requests("EMP-001")
    assert requests == []
    assert balance == 20


def test_ac_05_03_get_balance_returns_current_balance():
    svc, _, _ = _make_service()
    assert svc.get_balance("EMP-001") == 20


def test_ac_05_04_get_balance_nonexistent_employee_raises_not_found():
    svc, emp_repo, _ = _make_service()
    emp_repo.get.return_value = None
    with pytest.raises(NotFoundError):
        svc.get_balance("UNKNOWN")
