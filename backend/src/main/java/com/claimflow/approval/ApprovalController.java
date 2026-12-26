package com.claimflow.approval;

import com.claimflow.claim.dto.ClaimDetailResponse;
import com.claimflow.common.web.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

// role check (MANAGER) is in SecurityConfig; team check is in ApprovalService
@RestController
@RequestMapping("/api/approvals")
@RequiredArgsConstructor
public class ApprovalController {

    private final ApprovalService approvalService;

    private static Long managerId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }

    // oldest first: first in, first reviewed
    @GetMapping
    public PageResponse<ApprovalItemResponse> queue(
            @AuthenticationPrincipal Jwt jwt,
            @PageableDefault(size = 20, sort = "submittedAt", direction = Sort.Direction.ASC)
            Pageable pageable) {
        return approvalService.queue(managerId(jwt), pageable);
    }

    @GetMapping("/{id}")
    public ClaimDetailResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return approvalService.get(managerId(jwt), id);
    }

    @PostMapping("/{id}/approve")
    public ClaimDetailResponse approve(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return approvalService.approve(managerId(jwt), id);
    }

    @PostMapping("/{id}/reject")
    public ClaimDetailResponse reject(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                      @Valid @RequestBody RejectRequest request) {
        return approvalService.reject(managerId(jwt), id, request.comment());
    }
}