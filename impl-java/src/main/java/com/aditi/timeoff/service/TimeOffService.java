package com.aditi.timeoff.service;

import com.aditi.timeoff.exception.Exceptions.*;
import com.aditi.timeoff.model.Employee;
import com.aditi.timeoff.model.RequestStatus;
import com.aditi.timeoff.model.TimeOffRequest;
import com.aditi.timeoff.repository.Repositories.EmployeeRepository;
import com.aditi.timeoff.repository.Repositories.TimeOffRequestRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class TimeOffService {

    // Legal state transitions: "<CURRENT>:<action>" -> new status
    private static final Map<String, RequestStatus> LEGAL_TRANSITIONS = Map.of(
        "PENDING:approve",  RequestStatus.APPROVED,
        "PENDING:reject",   RequestStatus.REJECTED,
        "PENDING:cancel",   RequestStatus.CANCELLED,
        "APPROVED:cancel",  RequestStatus.CANCELLED
    );

    private final EmployeeRepository employeeRepo;
    private final TimeOffRequestRepository requestRepo;
    private final WorkingDayService workingDayService;

    public TimeOffService(EmployeeRepository employeeRepo,
                          TimeOffRequestRepository requestRepo,
                          WorkingDayService workingDayService) {
        this.employeeRepo = employeeRepo;
        this.requestRepo = requestRepo;
        this.workingDayService = workingDayService;
    }

    // ------------------------------------------------------------------ submit

    public TimeOffRequest submitRequest(String employeeId, LocalDate startDate,
                                        LocalDate endDate, String reason) {
        Employee employee = requireEmployee(employeeId);

        LocalDate today = LocalDate.now();
        if (!startDate.isAfter(today)) {
            throw new BusinessRuleException("start_date must be in the future.");
        }
        if (endDate.isBefore(startDate)) {
            throw new ValidationException("end_date must not be before start_date.");
        }

        int workingDays = workingDayService.countWorkingDays(startDate, endDate);

        if (workingDays > employee.getRemainingBalanceDays()) {
            throw new BusinessRuleException(
                "Request requires " + workingDays + " working days but employee has "
                + employee.getRemainingBalanceDays() + " remaining.");
        }

        List<TimeOffRequest> existing = requestRepo.findByEmployeeId(employeeId);
        for (TimeOffRequest req : existing) {
            if (req.getStatus() == RequestStatus.PENDING || req.getStatus() == RequestStatus.APPROVED) {
                boolean overlap = !(endDate.isBefore(req.getStartDate()) || startDate.isAfter(req.getEndDate()));
                if (overlap) {
                    throw new ConflictException(
                        "Date range overlaps with existing request " + req.getId() + " (" + req.getStatus() + ").");
                }
            }
        }

        TimeOffRequest newRequest = new TimeOffRequest(
            UUID.randomUUID().toString(), employeeId, startDate, endDate,
            workingDays, reason, Instant.now()
        );
        return requestRepo.save(newRequest);
    }

    // ----------------------------------------------------------------- approve

    public record ApproveResult(TimeOffRequest request, int remainingBalance) {}

    public ApproveResult approveRequest(String requestId) {
        TimeOffRequest request = requireRequest(requestId);
        RequestStatus newStatus = requireTransition(request.getStatus(), "approve");

        Employee employee = requireEmployee(request.getEmployeeId());
        employee.setRemainingBalanceDays(employee.getRemainingBalanceDays() - request.getWorkingDays());
        employeeRepo.save(employee);

        request.setStatus(newStatus);
        request.setDecidedAt(Instant.now());
        requestRepo.save(request);
        return new ApproveResult(request, employee.getRemainingBalanceDays());
    }

    // ------------------------------------------------------------------ reject

    public TimeOffRequest rejectRequest(String requestId, String reason) {
        TimeOffRequest request = requireRequest(requestId);
        RequestStatus newStatus = requireTransition(request.getStatus(), "reject");

        request.setStatus(newStatus);
        request.setDecidedAt(Instant.now());
        request.setRejectionReason(reason);
        return requestRepo.save(request);
    }

    // ------------------------------------------------------------------ cancel

    public record CancelResult(TimeOffRequest request, int balanceRestored) {}

    public CancelResult cancelRequest(String requestId) {
        TimeOffRequest request = requireRequest(requestId);
        boolean wasApproved = request.getStatus() == RequestStatus.APPROVED;
        requireTransition(request.getStatus(), "cancel");

        int restored = 0;
        if (wasApproved) {
            Employee employee = requireEmployee(request.getEmployeeId());
            employee.setRemainingBalanceDays(employee.getRemainingBalanceDays() + request.getWorkingDays());
            employeeRepo.save(employee);
            restored = request.getWorkingDays();
        }

        request.setStatus(RequestStatus.CANCELLED);
        requestRepo.save(request);
        return new CancelResult(request, restored);
    }

    // ----------------------------------------------------------------- list/balance

    public record ListResult(List<TimeOffRequest> requests, int remainingBalance) {}

    public ListResult listRequests(String employeeId) {
        Employee employee = requireEmployee(employeeId);
        List<TimeOffRequest> requests = requestRepo.findByEmployeeId(employeeId);
        return new ListResult(requests, employee.getRemainingBalanceDays());
    }

    public int getBalance(String employeeId) {
        return requireEmployee(employeeId).getRemainingBalanceDays();
    }

    // ------------------------------------------------------------ private helpers

    private Employee requireEmployee(String employeeId) {
        return employeeRepo.findById(employeeId)
            .orElseThrow(() -> new NotFoundException("Employee '" + employeeId + "' not found."));
    }

    private TimeOffRequest requireRequest(String requestId) {
        return requestRepo.findById(requestId)
            .orElseThrow(() -> new NotFoundException("Request '" + requestId + "' not found."));
    }

    private RequestStatus requireTransition(RequestStatus current, String action) {
        String key = current.name() + ":" + action;
        RequestStatus next = LEGAL_TRANSITIONS.get(key);
        if (next == null) {
            throw new ConflictException("Cannot '" + action + "' a request in '" + current + "' state.");
        }
        return next;
    }
}
