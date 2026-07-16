from enum import Enum
from datetime import date, datetime
from pydantic import BaseModel


class RequestStatus(str, Enum):
    PENDING = "PENDING"
    APPROVED = "APPROVED"
    REJECTED = "REJECTED"
    CANCELLED = "CANCELLED"


class Employee(BaseModel):
    id: str
    name: str
    remaining_balance_days: int = 20


class TimeOffRequest(BaseModel):
    id: str
    employee_id: str
    start_date: date
    end_date: date
    working_days: int
    reason: str
    status: RequestStatus = RequestStatus.PENDING
    submitted_at: datetime
    decided_at: datetime | None = None
    rejection_reason: str | None = None
