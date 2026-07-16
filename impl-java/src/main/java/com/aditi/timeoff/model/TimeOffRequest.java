package com.aditi.timeoff.model;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Represents a time-off request from submission through its terminal state.
 * workingDays is computed at submission and stored — never recomputed.
 */
public class TimeOffRequest {

    private String id;
    private String employeeId;
    private LocalDate startDate;
    private LocalDate endDate;
    private int workingDays;
    private String reason;
    private RequestStatus status;
    private Instant submittedAt;
    private Instant decidedAt;
    private String rejectionReason;

    public TimeOffRequest(String id, String employeeId, LocalDate startDate, LocalDate endDate,
                          int workingDays, String reason, Instant submittedAt) {
        this.id = id;
        this.employeeId = employeeId;
        this.startDate = startDate;
        this.endDate = endDate;
        this.workingDays = workingDays;
        this.reason = reason;
        this.status = RequestStatus.PENDING;
        this.submittedAt = submittedAt;
    }

    public String getId() { return id; }
    public String getEmployeeId() { return employeeId; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public int getWorkingDays() { return workingDays; }
    public String getReason() { return reason; }
    public RequestStatus getStatus() { return status; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public String getRejectionReason() { return rejectionReason; }

    public void setStatus(RequestStatus status) { this.status = status; }
    public void setDecidedAt(Instant decidedAt) { this.decidedAt = decidedAt; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
}
