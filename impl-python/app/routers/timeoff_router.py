from datetime import date
from functools import lru_cache

from fastapi import APIRouter, Depends
from pydantic import BaseModel

from app.repositories.employee_repo import (
    InMemoryEmployeeRepository,
    InMemoryTimeOffRequestRepository,
)
from app.repositories.base import EmployeeRepositoryBase, TimeOffRequestRepositoryBase
from app.services.timeoff_service import TimeOffService

router = APIRouter()


# ----------------------------------------------------------------- Dependency injection

# Singletons returned by the default providers — one store for the whole process lifetime.
# Tests override these via app.dependency_overrides to get isolated fresh stores.

@lru_cache(maxsize=1)
def _default_employee_repo() -> InMemoryEmployeeRepository:
    return InMemoryEmployeeRepository()


@lru_cache(maxsize=1)
def _default_request_repo() -> InMemoryTimeOffRequestRepository:
    return InMemoryTimeOffRequestRepository()


def get_service(
    emp_repo: EmployeeRepositoryBase = Depends(_default_employee_repo),
    req_repo: TimeOffRequestRepositoryBase = Depends(_default_request_repo),
) -> TimeOffService:
    return TimeOffService(emp_repo, req_repo)


# ----------------------------------------------------------------- Request/Response models

class SubmitRequestBody(BaseModel):
    employee_id: str
    start_date: date
    end_date: date
    reason: str


class ApproveRequestBody(BaseModel):
    manager_id: str


class RejectRequestBody(BaseModel):
    manager_id: str
    reason: str


class CancelRequestBody(BaseModel):
    employee_id: str


# ----------------------------------------------------------------- Endpoints

@router.post("/requests", status_code=201)
def submit_request(body: SubmitRequestBody, svc: TimeOffService = Depends(get_service)):
    request = svc.submit_request(
        employee_id=body.employee_id,
        start_date=body.start_date,
        end_date=body.end_date,
        reason=body.reason,
    )
    return {
        "request_id": request.id,
        "status": request.status,
        "working_days": request.working_days,
    }


@router.post("/requests/{request_id}/approve")
def approve_request(request_id: str, body: ApproveRequestBody, svc: TimeOffService = Depends(get_service)):
    request, remaining = svc.approve_request(request_id)
    return {
        "request_id": request.id,
        "status": request.status,
        "remaining_balance": remaining,
    }


@router.post("/requests/{request_id}/reject")
def reject_request(request_id: str, body: RejectRequestBody, svc: TimeOffService = Depends(get_service)):
    request = svc.reject_request(request_id, body.reason)
    return {"request_id": request.id, "status": request.status}


@router.post("/requests/{request_id}/cancel")
def cancel_request(request_id: str, body: CancelRequestBody, svc: TimeOffService = Depends(get_service)):
    request, restored = svc.cancel_request(request_id)
    return {
        "request_id": request.id,
        "status": request.status,
        "balance_restored": restored,
    }


@router.get("/employees/{employee_id}/requests")
def list_requests(employee_id: str, svc: TimeOffService = Depends(get_service)):
    requests, balance = svc.list_requests(employee_id)
    return {
        "employee_id": employee_id,
        "remaining_balance": balance,
        "requests": [r.model_dump(mode="json") for r in requests],
    }


@router.get("/employees/{employee_id}/balance")
def get_balance(employee_id: str, svc: TimeOffService = Depends(get_service)):
    balance = svc.get_balance(employee_id)
    return {"employee_id": employee_id, "remaining_balance": balance}
