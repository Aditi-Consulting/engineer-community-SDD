from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse

from app.models.errors import (
    BusinessRuleError,
    ConflictError,
    ErrorCode,
    ErrorResponse,
    NotFoundError,
    ValidationError,
)
from app.routers.timeoff_router import router

app = FastAPI(title="Time-Off Request & Approval Demo", version="1.0.0")

# ----------------------------------------------------------------- Exception handlers

@app.exception_handler(ValidationError)
async def validation_error_handler(request: Request, exc: ValidationError):
    return JSONResponse(
        status_code=400,
        content=ErrorResponse(error=ErrorCode.VALIDATION_ERROR, message=exc.message).model_dump(),
    )


@app.exception_handler(BusinessRuleError)
async def business_rule_error_handler(request: Request, exc: BusinessRuleError):
    return JSONResponse(
        status_code=422,
        content=ErrorResponse(error=ErrorCode.BUSINESS_RULE_ERROR, message=exc.message).model_dump(),
    )


@app.exception_handler(ConflictError)
async def conflict_error_handler(request: Request, exc: ConflictError):
    return JSONResponse(
        status_code=409,
        content=ErrorResponse(error=ErrorCode.CONFLICT_ERROR, message=exc.message).model_dump(),
    )


@app.exception_handler(NotFoundError)
async def not_found_error_handler(request: Request, exc: NotFoundError):
    return JSONResponse(
        status_code=404,
        content=ErrorResponse(error=ErrorCode.NOT_FOUND_ERROR, message=exc.message).model_dump(),
    )


# ----------------------------------------------------------------- Routes

app.include_router(router)
