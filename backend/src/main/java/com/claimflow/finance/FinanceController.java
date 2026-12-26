package com.claimflow.finance;

import com.claimflow.claim.dto.ClaimDetailResponse;
import com.claimflow.common.web.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

// role check (ADMIN) is in SecurityConfig
@RestController
@RequestMapping("/api/finance/claims")
@RequiredArgsConstructor
public class FinanceController {

    private final FinanceService financeService;

    @GetMapping
    public PageResponse<PayableClaimResponse> payable(@PageableDefault(size = 20) Pageable pageable) {
        return financeService.payable(pageable);
    }

    @GetMapping("/{id}")
    public ClaimDetailResponse get(@PathVariable Long id) {
        return financeService.get(id);
    }

    @PostMapping("/{id}/pay")
    public ClaimDetailResponse pay(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return financeService.pay(Long.valueOf(jwt.getSubject()), id);
    }
}