package com.claimflow.claim;

import com.claimflow.claim.dto.ClaimDetailResponse;
import com.claimflow.claim.dto.ClaimSummaryResponse;
import com.claimflow.claim.dto.CreateClaimRequest;
import com.claimflow.common.web.PageResponse;
import com.claimflow.claim.dto.UpdateClaimRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/claims")
@RequiredArgsConstructor
public class ClaimController {

    // TODO(CF-11): temporary. Replace with the authenticated user from Spring Security.
    private static final String USER_HEADER = "X-User-Id";

    private final ClaimService claimService;

    @PostMapping
    public ResponseEntity<ClaimDetailResponse> create(@RequestHeader(USER_HEADER) Long userId,
                                                      @Valid @RequestBody CreateClaimRequest request) {
        ClaimDetailResponse created = claimService.create(userId, request);
        return ResponseEntity.created(URI.create("/api/claims/" + created.id())).body(created);
    }

    @GetMapping
    public PageResponse<ClaimSummaryResponse> listMine(
            @RequestHeader(USER_HEADER) Long userId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return claimService.listMine(userId, pageable);
    }

    @GetMapping("/{id}")
    public ClaimDetailResponse getMine(@RequestHeader(USER_HEADER) Long userId,
                                       @PathVariable Long id) {
        return claimService.getMine(userId, id);
    }

    @PutMapping("/{id}")
    public ClaimDetailResponse update(@RequestHeader(USER_HEADER) Long userId, @PathVariable Long id, @Valid @RequestBody UpdateClaimRequest request){
        return claimService.update(userId,id,request);
    }
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMine(@RequestHeader(USER_HEADER) Long userId, @PathVariable Long id) {
        claimService.deleteMine(userId, id);
    }
}