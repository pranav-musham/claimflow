package com.claimflow.claim;

import com.claimflow.category.ExpenseCategory;
import com.claimflow.category.ExpenseCategoryRepository;
import com.claimflow.claim.dto.*;
import com.claimflow.common.exception.BadRequestException;
import com.claimflow.common.exception.ConflictException;
import com.claimflow.common.exception.NotFoundException;
import com.claimflow.common.web.PageResponse;
import com.claimflow.user.User;
import com.claimflow.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ClaimService {

    private final ClaimRepository claimRepository;
    private final ClaimStatusHistoryRepository historyRepository;
    private final UserRepository userRepository;
    private final ExpenseCategoryRepository categoryRepository;

    @Transactional
    public ClaimDetailResponse create(Long userId, CreateClaimRequest request) {
        User employee = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User " + userId + " not found"));

        Claim claim = new Claim(employee, request.title());
        claim.setDescription(request.description());
        buildItems(request.items()).forEach(claim::addItem);
        claimRepository.save(claim);
        return ClaimDetailResponse.from(claim);
    }

    public PageResponse<ClaimSummaryResponse> listMine(Long userId, Pageable pageable) {
        return PageResponse.from(claimRepository.findSummariesByEmployeeId(userId, pageable));
    }

    public ClaimDetailResponse getMine(Long userId, Long claimId) {
        return ClaimDetailResponse.from(findOwnedClaim(userId, claimId));
    }

    @Transactional
    public ClaimDetailResponse update(Long userId, Long claimId, UpdateClaimRequest request) {
        Claim claim = findOwnedClaim(userId, claimId);                       // 404 if not yours

        // Optimistic locking, part 1: the client edited an old copy.
        // (Setting claim.version from the request would NOT make Hibernate check it.)
        if (!claim.getVersion().equals(request.version())) {
            throw new ConflictException("Claim " + claimId + " was modified by someone else. "
                    + "Reload it (current version " + claim.getVersion() + ") and try again.");
        }
        // REJECTED -> DRAFT claims land here as DRAFT, so they can be fixed and resubmitted.
        if (claim.getStatus() != ClaimStatus.DRAFT) {
            throw new ConflictException("Only draft claims can be edited");
        }

        List<ClaimLineItem> newItems = buildItems(request.items());          // 400 on bad category

        claim.setTitle(request.title());
        claim.setDescription(request.description());
        claim.replaceItems(newItems);

        // Flush now, not at commit, so the response carries the NEW version, new item ids
        // and new updatedAt. Optimistic locking, part 2: if another request committed
        // between our SELECT and this UPDATE, @Version makes this flush fail
        // (ObjectOptimisticLockingFailureException -> 409 in the handler).
        claimRepository.flush();
        return ClaimDetailResponse.from(claim);
    }

    @Transactional
    public void deleteMine(Long userId, Long claimId) {
        Claim claim = findOwnedClaim(userId, claimId);
        if (claim.getStatus() != ClaimStatus.DRAFT) {
            throw new ConflictException("Only draft claims can be deleted");
        }
        if (historyRepository.existsByClaimId(claimId)) {
            throw new ConflictException("Claims that were previously submitted cannot be deleted");
        }
        claimRepository.delete(claim);
    }

    // someone else's claim -> 404, not 403: don't reveal that the id exists
    private Claim findOwnedClaim(Long userId, Long claimId) {
        return claimRepository.findWithItemsById(claimId)
                .filter(c -> c.getEmployee().getId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Claim " + claimId + " not found"));
    }

    // shared by create and update: validate categories once, then build the entities
    private List<ClaimLineItem> buildItems(List<LineItemRequest> requests) {
        Map<Long, ExpenseCategory> categories = loadActiveCategories(requests);
        return requests.stream()
                .map(r -> new ClaimLineItem(categories.get(r.categoryId()),
                        r.expenseDate(), r.amount(), r.description()))
                .toList();
    }

    // one query for all categories (findAllById), not one per line item
    private Map<Long, ExpenseCategory> loadActiveCategories(List<LineItemRequest> items) {
        Set<Long> ids = items.stream().map(LineItemRequest::categoryId).collect(Collectors.toSet());
        Map<Long, ExpenseCategory> found = categoryRepository.findAllById(ids).stream()
                .filter(ExpenseCategory::isActive)
                .collect(Collectors.toMap(ExpenseCategory::getId, Function.identity()));

        Set<Long> missing = new HashSet<>(ids);
        missing.removeAll(found.keySet());
        if (!missing.isEmpty()) {
            throw new BadRequestException("Unknown or inactive category ids: " + missing);
        }
        return found;
    }

    @Transactional
    public ClaimDetailResponse submit(Long userId, Long claimId) {
        Claim claim = findOwnedClaim(userId, claimId);                         // 404 if not yours
        // business rule: someone must be able to approve it, or it would sit in limbo forever
        if (claim.getEmployee().getManager() == null) {
            throw new ConflictException("You have no manager assigned to approve this claim");
        }
        historyRepository.save(claim.changeStatus(ClaimStatus.SUBMITTED, claim.getEmployee(), null));
        claimRepository.flush();                                               // new version in the response
        return ClaimDetailResponse.from(claim);
    }

    @Transactional
    public ClaimDetailResponse reopen(Long userId, Long claimId) {
        Claim claim = findOwnedClaim(userId, claimId);
        historyRepository.save(claim.changeStatus(ClaimStatus.DRAFT, claim.getEmployee(),
                "Reopened for corrections"));
        claimRepository.flush();
        return ClaimDetailResponse.from(claim);
    }

    public List<StatusHistoryResponse> history(Long userId, Long claimId) {
        findOwnedClaim(userId, claimId);                                       // 404 if not yours
        return historyRepository.findTimeline(claimId).stream()
                .map(StatusHistoryResponse::from)
                .toList();
    }
}