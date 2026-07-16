import uuid
from datetime import date, datetime, timezone

from app.models.domain import Employee, RequestStatus, TimeOffRequest
from app.models.errors import BusinessRuleError, ConflictError, NotFoundError, ValidationError
from app.repositories.base import EmployeeRepositoryBase, TimeOffRequestRepositoryBase
from app.services.working_days import count_working_days

# Legal state transitions: (current_status, action) -> new_status
_LEGAL_TRANSITIONS: dict[tuple[RequestStatus, str], RequestStatus] = {
    (RequestStatus.PENDING, "approve"): RequestStatus.APPROVED,
    (RequestStatus.PENDING, "reject"): RequestStatus.REJECTED,
    (RequestStatus.PENDING, "cancel"): RequestStatus.CANCELLED,
    (RequestStatus.APPROVED, "cancel"): RequestStatus.CANCELLED,
}


class TimeOffService:
    def __init__(
        self,
        employee_repo: EmployeeRepositoryBase,
        request_repo: TimeOffRequestRepositoryBase,
    ) -> None:
        self._employees = employee_repo
        self._requests = request_repo

    # ------------------------------------------------------------------ submit

    def submit_request(
        self,
        employee_id: str,
        start_date: date,
        end_date: date,
        reason: str,
    ) -> TimeOffRequest:
        employee = self._require_employee(employee_id)

        today = datetime.now(tz=timezone.utc).date()
        if start_date <= today:
            raise BusinessRuleError("start_date must be in the future.")
        if end_date < start_date:
            raise ValidationError("end_date must not be before start_date.")

        working_days = count_working_days(start_date, end_date)

        if working_days > employee.remaining_balance_days:
            raise BusinessRuleError(
                f"Request requires {working_days} working days but employee has "
                f"{employee.remaining_balance_days} remaining."
            )

        existing = self._requests.list_by_employee(employee_id)
        for req in existing:
            if req.status in (RequestStatus.PENDING, RequestStatus.APPROVED):
                if not (end_date < req.start_date or start_date > req.end_date):
                    raise ConflictError(
                        f"Date range overlaps with existing request {req.id} ({req.status})."
                    )

        new_request = TimeOffRequest(
            id=str(uuid.uuid4()),
            employee_id=employee_id,
            start_date=start_date,
            end_date=end_date,
            working_days=working_days,
            reason=reason,
            status=RequestStatus.PENDING,
            submitted_at=datetime.now(tz=timezone.utc),
        )
        return self._requests.save(new_request)

    # ----------------------------------------------------------------- approve

    def approve_request(self, request_id: str) -> tuple[TimeOffRequest, int]:
        request = self._require_request(request_id)
        new_status = self._require_transition(request.status, "approve")

        employee = self._require_employee(request.employee_id)
        employee.remaining_balance_days -= request.working_days
        self._employees.save(employee)

        request.status = new_status
        request.decided_at = datetime.now(tz=timezone.utc)
        self._requests.save(request)
        return request, employee.remaining_balance_days

    # ------------------------------------------------------------------ reject

    def reject_request(self, request_id: str, reason: str) -> TimeOffRequest:
        request = self._require_request(request_id)
        new_status = self._require_transition(request.status, "reject")

        request.status = new_status
        request.decided_at = datetime.now(tz=timezone.utc)
        request.rejection_reason = reason
        return self._requests.save(request)

    # ------------------------------------------------------------------ cancel

    def cancel_request(self, request_id: str) -> tuple[TimeOffRequest, int]:
        request = self._require_request(request_id)
        new_status = self._require_transition(request.status, "cancel")

        balance_restored = 0
        if request.status == RequestStatus.APPROVED:
            employee = self._require_employee(request.employee_id)
            employee.remaining_balance_days += request.working_days
            self._employees.save(employee)
            balance_restored = request.working_days

        request.status = new_status
        self._requests.save(request)
        return request, balance_restored

    # --------------------------------------------------------------- list/balance

    def list_requests(self, employee_id: str) -> tuple[list[TimeOffRequest], int]:
        employee = self._require_employee(employee_id)
        requests = self._requests.list_by_employee(employee_id)
        return requests, employee.remaining_balance_days

    def get_balance(self, employee_id: str) -> int:
        employee = self._require_employee(employee_id)
        return employee.remaining_balance_days

    # ------------------------------------------------------------ private helpers

    def _require_employee(self, employee_id: str) -> Employee:
        employee = self._employees.get(employee_id)
        if employee is None:
            raise NotFoundError(f"Employee '{employee_id}' not found.")
        return employee

    def _require_request(self, request_id: str) -> TimeOffRequest:
        request = self._requests.get(request_id)
        if request is None:
            raise NotFoundError(f"Request '{request_id}' not found.")
        return request

    def _require_transition(self, current: RequestStatus, action: str) -> RequestStatus:
        new_status = _LEGAL_TRANSITIONS.get((current, action))
        if new_status is None:
            raise ConflictError(
                f"Cannot '{action}' a request in '{current}' state."
            )
        return new_status
