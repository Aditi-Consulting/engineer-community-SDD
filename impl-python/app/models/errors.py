from enum import Enum
from pydantic import BaseModel


class ErrorCode(str, Enum):
    VALIDATION_ERROR = "VALIDATION_ERROR"
    BUSINESS_RULE_ERROR = "BUSINESS_RULE_ERROR"
    CONFLICT_ERROR = "CONFLICT_ERROR"
    NOT_FOUND_ERROR = "NOT_FOUND_ERROR"


class ErrorResponse(BaseModel):
    error: ErrorCode
    message: str


class ValidationError(Exception):
    def __init__(self, message: str):
        super().__init__(message)
        self.message = message


class BusinessRuleError(Exception):
    def __init__(self, message: str):
        super().__init__(message)
        self.message = message


class ConflictError(Exception):
    def __init__(self, message: str):
        super().__init__(message)
        self.message = message


class NotFoundError(Exception):
    def __init__(self, message: str):
        super().__init__(message)
        self.message = message
