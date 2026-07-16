package com.aditi.timeoff.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public class Dtos {

    public record SubmitRequestDto(
        @NotBlank String employeeId,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotBlank String reason
    ) {}

    public record ApproveRequestDto(
        @NotBlank String managerId
    ) {}

    public record RejectRequestDto(
        @NotBlank String managerId,
        @NotBlank String reason
    ) {}

    public record CancelRequestDto(
        @NotBlank String employeeId
    ) {}

    public record ErrorResponse(String error, String message) {}
}
