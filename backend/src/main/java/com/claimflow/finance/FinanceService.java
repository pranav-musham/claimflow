package com.claimflow.finance;

import com.claimflow.claim.Claim;
import com.claimflow.claim.ClaimRepository;
import com.claimflow.claim.ClaimStatus;
import com.claimflow.claim.ClaimStatusHistoryRepository;
import com.claimflow.claim.dto.ClaimDetailResponse;
import com.claimflow.common.exception.NotFoundException;
import com.claimflow.common.web.PageResponse;
import com.claimflow.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FinanceService {

    private final PayableClaimRepository payableRepository;
    private final ClaimRepository claimRepository;
    private final ClaimStatusHistoryRepository historyRepository;
    private final UserRepository userRepository;

    public PageResponse<PayableClaimResponse> payable(Pageable pageable) {
        // the query fixes its own order (oldest approval first); drop any client ?sort=...
        // so nobody can inject an order on a property the projection doesn't have
        Pageable pageOnly = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return PageResponse.from(payableRepository.findPayable(ClaimStatus.APPROVED, pageOnly));
    }

    public ClaimDetailResponse get(Long claimId) {
        return ClaimDetailResponse.from(findVisibleClaim(claimId));
    }

    @Transactional
    public ClaimDetailResponse pay(Long adminId, Long claimId) {
        Claim claim = findVisibleClaim(claimId);
        // state machine: only APPROVED -> PAID is legal; PAID -> anything is impossible (409)
        historyRepository.save(claim.changeStatus(ClaimStatus.PAID,
                userRepository.getReferenceById(adminId), null));
        claimRepository.flush();
        return ClaimDetailResponse.from(claim);
    }

    // Finance sees every employee's claims, but drafts stay private to their owner.
    private Claim findVisibleClaim(Long claimId) {
        return claimRepository.findWithItemsById(claimId)
                .filter(c -> c.getStatus() != ClaimStatus.DRAFT)
                .orElseThrow(() -> new NotFoundException("Claim " + claimId + " not found"));
    }
}