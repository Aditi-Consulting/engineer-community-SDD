from app.models.domain import Employee, TimeOffRequest
from app.repositories.base import EmployeeRepositoryBase, TimeOffRequestRepositoryBase

_SEED_EMPLOYEES = [
    Employee(id="EMP-001", name="Alice Johnson", remaining_balance_days=20),
    Employee(id="EMP-002", name="Bob Martinez", remaining_balance_days=20),
    Employee(id="EMP-003", name="Carol White", remaining_balance_days=20),
]


class InMemoryEmployeeRepository(EmployeeRepositoryBase):
    def __init__(self) -> None:
        self._store: dict[str, Employee] = {e.id: e for e in _SEED_EMPLOYEES}

    def get(self, employee_id: str) -> Employee | None:
        return self._store.get(employee_id)

    def save(self, employee: Employee) -> Employee:
        self._store[employee.id] = employee
        return employee

    def all(self) -> list[Employee]:
        return list(self._store.values())


class InMemoryTimeOffRequestRepository(TimeOffRequestRepositoryBase):
    def __init__(self) -> None:
        self._store: dict[str, TimeOffRequest] = {}

    def get(self, request_id: str) -> TimeOffRequest | None:
        return self._store.get(request_id)

    def save(self, request: TimeOffRequest) -> TimeOffRequest:
        self._store[request.id] = request
        return request

    def list_by_employee(self, employee_id: str) -> list[TimeOffRequest]:
        return sorted(
            [r for r in self._store.values() if r.employee_id == employee_id],
            key=lambda r: r.submitted_at,
        )
