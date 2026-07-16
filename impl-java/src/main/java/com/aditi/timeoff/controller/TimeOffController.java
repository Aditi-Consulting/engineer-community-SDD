package com.aditi.timeoff.controller;

import com.aditi.timeoff.dto.Dtos.*;
import com.aditi.timeoff.model.TimeOffRequest;
import com.aditi.timeoff.service.TimeOffService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class TimeOffController {

    private final TimeOffService service;

    public TimeOffController(TimeOffService service) {
        this.service = service;
    }

    @PostMapping("/requests")
    public ResponseEntity<Map<String, Object>> submitRequest(@Valid @RequestBody SubmitRequestDto body) {
        TimeOffRequest req = service.submitRequest(
            body.employeeId(), body.startDate(), body.endDate(), body.reason());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
            "requestId", req.getId(),
            "status", req.getStatus(),
            "workingDays", req.getWorkingDays()
        ));
    }

    @PostMapping("/requests/{requestId}/approve")
    public ResponseEntity<Map<String, Object>> approveRequest(
            @PathVariable String requestId,
            @Valid @RequestBody ApproveRequestDto body) {
        TimeOffService.ApproveResult result = service.approveRequest(requestId);
        return ResponseEntity.ok(Map.of(
            "requestId", result.request().getId(),
            "status", result.request().getStatus(),
            "remainingBalance", result.remainingBalance()
        ));
    }

    @PostMapping("/requests/{requestId}/reject")
    public ResponseEntity<Map<String, Object>> rejectRequest(
            @PathVariable String requestId,
            @Valid @RequestBody RejectRequestDto body) {
        TimeOffRequest req = service.rejectRequest(requestId, body.reason());
        return ResponseEntity.ok(Map.of(
            "requestId", req.getId(),
            "status", req.getStatus()
        ));
    }

    @PostMapping("/requests/{requestId}/cancel")
    public ResponseEntity<Map<String, Object>> cancelRequest(
            @PathVariable String requestId,
            @Valid @RequestBody CancelRequestDto body) {
        TimeOffService.CancelResult result = service.cancelRequest(requestId);
        return ResponseEntity.ok(Map.of(
            "requestId", result.request().getId(),
            "status", result.request().getStatus(),
            "balanceRestored", result.balanceRestored()
        ));
    }

    @GetMapping("/employees/{employeeId}/requests")
    public ResponseEntity<Map<String, Object>> listRequests(@PathVariable String employeeId) {
        TimeOffService.ListResult result = service.listRequests(employeeId);
        List<Map<String, Object>> requestList = result.requests().stream().map(r -> Map.<String, Object>of(
            "id", r.getId(),
            "startDate", r.getStartDate().toString(),
            "endDate", r.getEndDate().toString(),
            "workingDays", r.getWorkingDays(),
            "status", r.getStatus(),
            "reason", r.getReason()
        )).toList();
        return ResponseEntity.ok(Map.of(
            "employeeId", employeeId,
            "remainingBalance", result.remainingBalance(),
            "requests", requestList
        ));
    }

    @GetMapping("/employees/{employeeId}/balance")
    public ResponseEntity<Map<String, Object>> getBalance(@PathVariable String employeeId) {
        int balance = service.getBalance(employeeId);
        return ResponseEntity.ok(Map.of(
            "employeeId", employeeId,
            "remainingBalance", balance
        ));
    }
}
