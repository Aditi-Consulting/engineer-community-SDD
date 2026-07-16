package com.aditi.timeoff;

import com.aditi.timeoff.exception.Exceptions.*;
import com.aditi.timeoff.model.Employee;
import com.aditi.timeoff.model.RequestStatus;
import com.aditi.timeoff.model.TimeOffRequest;
import com.aditi.timeoff.repository.Repositories.EmployeeRepository;
import com.aditi.timeoff.repository.Repositories.TimeOffRequestRepository;
import com.aditi.timeoff.service.TimeOffService;
import com.aditi.timeoff.service.WorkingDayService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TimeOffServiceTest {

    @Mock EmployeeRepository employeeRepo;
    @Mock TimeOffRequestRepository requestRepo;
    @Mock WorkingDayService workingDayService;

    @InjectMocks TimeOffService service;

    static final LocalDate FUTURE_START = LocalDate.of(2026, 8, 3);
    static final LocalDate FUTURE_END   = LocalDate.of(2026, 8, 7);
    static final Employee  ALICE = new Employee("EMP-001", "Alice Johnson", 20);

    TimeOffRequest pendingRequest(RequestStatus status) {
        TimeOffRequest r = new TimeOffRequest(
            "REQ-001", "EMP-001", FUTURE_START, FUTURE_END, 5, "Holiday", Instant.now());
        r.setStatus(status);
        return r;
    }

    @BeforeEach
    void defaultStubs() {
        lenient().when(employeeRepo.findById("EMP-001")).thenReturn(Optional.of(ALICE));
        lenient().when(requestRepo.findByEmployeeId("EMP-001")).thenReturn(List.of());
        lenient().when(requestRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(employeeRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(workingDayService.countWorkingDays(FUTURE_START, FUTURE_END)).thenReturn(5);
    }

    // ========================== US-01 Submit

    @Test
    void ac_01_01_submitValidRequest_thenReturnsPending() {
        TimeOffRequest result = service.submitRequest("EMP-001", FUTURE_START, FUTURE_END, "Holiday");
        assertThat(result.getStatus()).isEqualTo(RequestStatus.PENDING);
        assertThat(result.getWorkingDays()).isEqualTo(5);
    }

    @Test
    void ac_01_02_submitEndBeforeStart_thenValidationException() {
        assertThatThrownBy(() -> service.submitRequest("EMP-001", FUTURE_END, FUTURE_START, "Holiday"))
            .isInstanceOf(ValidationException.class);
    }

    @Test
    void ac_01_03_submitStartDateTodayOrPast_thenBusinessRuleException() {
        assertThatThrownBy(() ->
            service.submitRequest("EMP-001", LocalDate.now(), FUTURE_END, "Holiday"))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void ac_01_04_submitOverlappingExistingPending_thenConflictException() {
        TimeOffRequest existing = pendingRequest(RequestStatus.PENDING);
        when(requestRepo.findByEmployeeId("EMP-001")).thenReturn(List.of(existing));
        assertThatThrownBy(() -> service.submitRequest("EMP-001", FUTURE_START, FUTURE_END, "Holiday"))
            .isInstanceOf(ConflictException.class);
    }

    @Test
    void ac_01_05_submitExceedsBalance_thenBusinessRuleException() {
        Employee lowBalance = new Employee("EMP-001", "Alice", 2);
        when(employeeRepo.findById("EMP-001")).thenReturn(Optional.of(lowBalance));
        assertThatThrownBy(() -> service.submitRequest("EMP-001", FUTURE_START, FUTURE_END, "Holiday"))
            .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void ac_01_06_submitUnknownEmployee_thenNotFoundException() {
        when(employeeRepo.findById("GHOST")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.submitRequest("GHOST", FUTURE_START, FUTURE_END, "Holiday"))
            .isInstanceOf(NotFoundException.class);
    }

    // ========================== US-02 Approve

    @Test
    void ac_02_01_approvePending_thenApprovedAndBalanceReduced() {
        when(requestRepo.findById("REQ-001")).thenReturn(Optional.of(pendingRequest(RequestStatus.PENDING)));
        TimeOffService.ApproveResult result = service.approveRequest("REQ-001");
        assertThat(result.request().getStatus()).isEqualTo(RequestStatus.APPROVED);
        assertThat(result.remainingBalance()).isEqualTo(15);
    }

    @Test
    void ac_02_02_approveNonPending_thenConflictException() {
        when(requestRepo.findById("REQ-001")).thenReturn(Optional.of(pendingRequest(RequestStatus.APPROVED)));
        assertThatThrownBy(() -> service.approveRequest("REQ-001"))
            .isInstanceOf(ConflictException.class);
    }

    @Test
    void ac_02_03_approveNonExistent_thenNotFoundException() {
        when(requestRepo.findById("MISSING")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.approveRequest("MISSING"))
            .isInstanceOf(NotFoundException.class);
    }

    // ========================== US-03 Reject

    @Test
    void ac_03_01_rejectPending_thenRejectedAndBalanceUnchanged() {
        when(requestRepo.findById("REQ-001")).thenReturn(Optional.of(pendingRequest(RequestStatus.PENDING)));
        TimeOffRequest result = service.rejectRequest("REQ-001", "Busy period");
        assertThat(result.getStatus()).isEqualTo(RequestStatus.REJECTED);
        verify(employeeRepo, never()).save(any());
    }

    @Test
    void ac_03_02_rejectNonPending_thenConflictException() {
        when(requestRepo.findById("REQ-001")).thenReturn(Optional.of(pendingRequest(RequestStatus.CANCELLED)));
        assertThatThrownBy(() -> service.rejectRequest("REQ-001", "Too late"))
            .isInstanceOf(ConflictException.class);
    }

    @Test
    void ac_03_03_rejectNonExistent_thenNotFoundException() {
        when(requestRepo.findById("MISSING")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.rejectRequest("MISSING", "n/a"))
            .isInstanceOf(NotFoundException.class);
    }

    // ========================== US-04 Cancel

    @Test
    void ac_04_01_cancelPending_thenCancelledAndBalanceUnchanged() {
        when(requestRepo.findById("REQ-001")).thenReturn(Optional.of(pendingRequest(RequestStatus.PENDING)));
        TimeOffService.CancelResult result = service.cancelRequest("REQ-001");
        assertThat(result.request().getStatus()).isEqualTo(RequestStatus.CANCELLED);
        assertThat(result.balanceRestored()).isEqualTo(0);
        verify(employeeRepo, never()).save(any());
    }

    @Test
    void ac_04_02_cancelApproved_thenCancelledAndBalanceRestored() {
        when(requestRepo.findById("REQ-001")).thenReturn(Optional.of(pendingRequest(RequestStatus.APPROVED)));
        TimeOffService.CancelResult result = service.cancelRequest("REQ-001");
        assertThat(result.request().getStatus()).isEqualTo(RequestStatus.CANCELLED);
        assertThat(result.balanceRestored()).isEqualTo(5);
        verify(employeeRepo).save(any());
    }

    @Test
    void ac_04_03_cancelRejected_thenConflictException() {
        when(requestRepo.findById("REQ-001")).thenReturn(Optional.of(pendingRequest(RequestStatus.REJECTED)));
        assertThatThrownBy(() -> service.cancelRequest("REQ-001"))
            .isInstanceOf(ConflictException.class);
    }

    @Test
    void ac_04_04_cancelNonExistent_thenNotFoundException() {
        when(requestRepo.findById("MISSING")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.cancelRequest("MISSING"))
            .isInstanceOf(NotFoundException.class);
    }

    // ========================== US-05 List & Balance

    @Test
    void ac_05_01_listRequests_thenReturnsSortedBySubmittedAt() {
        TimeOffRequest r1 = pendingRequest(RequestStatus.PENDING);
        when(requestRepo.findByEmployeeId("EMP-001")).thenReturn(List.of(r1));
        TimeOffService.ListResult result = service.listRequests("EMP-001");
        assertThat(result.requests()).hasSize(1);
    }

    @Test
    void ac_05_02_listRequestsEmpty_thenReturnsFullBalance() {
        when(requestRepo.findByEmployeeId("EMP-001")).thenReturn(List.of());
        TimeOffService.ListResult result = service.listRequests("EMP-001");
        assertThat(result.requests()).isEmpty();
        assertThat(result.remainingBalance()).isEqualTo(20);
    }

    @Test
    void ac_05_03_getBalance_thenReturnsCurrentBalance() {
        assertThat(service.getBalance("EMP-001")).isEqualTo(20);
    }

    @Test
    void ac_05_04_getBalanceUnknownEmployee_thenNotFoundException() {
        when(employeeRepo.findById("GHOST")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getBalance("GHOST"))
            .isInstanceOf(NotFoundException.class);
    }
}
