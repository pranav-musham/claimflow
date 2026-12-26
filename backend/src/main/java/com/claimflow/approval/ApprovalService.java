package com.claimflow.approval;

import com.claimflow.claim.Claim;
import com.claimflow.claim.ClaimRepository;
import com.claimflow.claim.ClaimStatus;
import com.claimflow.claim.ClaimStatusHistoryRepository;
import com.claimflow.claim.dto.ClaimDetailResponse;
import com.claimflow.common.exception.NotFoundException;
import com.claimflow.common.web.PageResponse;
import com.claimflow.user.User;
import com.claimflow.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ApprovalService {

    private final ClaimRepository claimRepository;
    private final ClaimStatusHistoryRepository historyRepository;
    private final UserRepository userRepository;

    public PageResponse<ApprovalItemResponse> queue(Long managerId, Pageable pageable) {
        return PageResponse.from(
                claimRepository.findApprovalQueue(managerId, ClaimStatus.SUBMITTED, pageable));
    }

    public ClaimDetailResponse get(Long managerId, Long claimId) {
        return ClaimDetailResponse.from(findTeamClaim(managerId, claimId));
    }

    @Transactional
    public ClaimDetailResponse approve(Long managerId, Long claimId) {
        Claim claim = findTeamClaim(managerId, claimId);
        // state machine decides: only SUBMITTED -> APPROVED is legal (else 409)
        historyRepository.save(claim.changeStatus(ClaimStatus.APPROVED, manager(managerId), null));
        claimRepository.flush();
        return ClaimDetailResponse.from(claim);
    }

    @Transactional
    public ClaimDetailResponse reject(Long managerId, Long claimId, String comment) {
        Claim claim = findTeamClaim(managerId, claimId);
        historyRepository.save(claim.changeStatus(ClaimStatus.REJECTED, manager(managerId), comment.trim()));
        claimRepository.flush();
        return ClaimDetailResponse.from(claim);
    }

    // A manager may only see claims that:
    //   1. belong to one of their direct reports (so never their own: a user can't manage themselves)
    //   2. have been submitted (an employee's drafts are private)
    // Anything else -> 404, so a manager can't probe other teams' claim ids.
    private Claim findTeamClaim(Long managerId, Long claimId) {
        return claimRepository.findWithItemsById(claimId)
                .filter(c -> c.getStatus() != ClaimStatus.DRAFT)
                .filter(c -> {
                    User boss = c.getEmployee().getManager();
                    return boss != null && boss.getId().equals(managerId);
                })
                .orElseThrow(() -> new NotFoundException("Claim " + claimId + " not found"));
    }

    // getReferenceById: a lazy proxy, no SELECT. We only need it as the history row's foreign key.
    private User manager(Long managerId) {
        return userRepository.getReferenceById(managerId);
    }
}