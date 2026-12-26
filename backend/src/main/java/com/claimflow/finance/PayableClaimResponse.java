package com.claimflow.finance;

import java.math.BigDecimal;
import java.time.Instant;

// one row in Finance's payment queue
public record PayableClaimResponse(Long claimId, String employeeName, String approvedBy,
                                   String title, BigDecimal total, Instant approvedAt) {}