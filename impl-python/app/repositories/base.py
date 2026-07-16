from abc import ABC, abstractmethod
from app.models.domain import Employee, TimeOffRequest


class EmployeeRepositoryBase(ABC):
    @abstractmethod
    def get(self, employee_id: str) -> Employee | None: ...

    @abstractmethod
    def save(self, employee: Employee) -> Employee: ...

    @abstractmethod
    def all(self) -> list[Employee]: ...


class TimeOffRequestRepositoryBase(ABC):
    @abstractmethod
    def get(self, request_id: str) -> TimeOffRequest | None: ...

    @abstractmethod
    def save(self, request: TimeOffRequest) -> TimeOffRequest: ...

    @abstractmethod
    def list_by_employee(self, employee_id: str) -> list[TimeOffRequest]: ...
