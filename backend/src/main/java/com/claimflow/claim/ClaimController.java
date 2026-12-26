package com.claimflow.claim;

import com.claimflow.claim.dto.*;
import com.claimflow.common.web.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/claims")
@RequiredArgsConstructor
public class ClaimController {

    private final ClaimService claimService;

    // the caller's id comes from the verified token's "sub" claim, never from the client
    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }

    @PostMapping
    public ResponseEntity<ClaimDetailResponse> create(@AuthenticationPrincipal Jwt jwt,
                                                      @Valid @RequestBody CreateClaimRequest request) {
        ClaimDetailResponse created = claimService.create(userId(jwt), request);
        return ResponseEntity.created(URI.create("/api/claims/" + created.id())).body(created);
    }

    @GetMapping
    public PageResponse<ClaimSummaryResponse> listMine(
            @AuthenticationPrincipal Jwt jwt,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return claimService.listMine(userId(jwt), pageable);
    }

    @GetMapping("/{id}")
    public ClaimDetailResponse getMine(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return claimService.getMine(userId(jwt), id);
    }

    @PutMapping("/{id}")
    public ClaimDetailResponse update(@AuthenticationPrincipal Jwt jwt,
                                      @PathVariable Long id,
                                      @Valid @RequestBody UpdateClaimRequest request) {
        return claimService.update(userId(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMine(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        claimService.deleteMine(userId(jwt), id);
    }

    // actions as sub-resources: clearer than PATCH {"status": "SUBMITTED"},
    // because each action has its own rules, permissions and side effects
    @PostMapping("/{id}/submit")
    public ClaimDetailResponse submit(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return claimService.submit(userId(jwt), id);
    }

    @PostMapping("/{id}/reopen")
    public ClaimDetailResponse reopen(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return claimService.reopen(userId(jwt), id);
    }

    @GetMapping("/{id}/history")
    public List<StatusHistoryResponse> history(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return claimService.history(userId(jwt), id);
    }
}