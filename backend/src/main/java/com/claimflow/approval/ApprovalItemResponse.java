package com.claimflow.approval;

import java.math.BigDecimal;
import java.time.Instant;

// one row in the manager's queue: enough to decide what to open first
public record ApprovalItemResponse(Long claimId, Long employeeId, String employeeName,
                                   String title, BigDecimal total, Instant submittedAt) {}