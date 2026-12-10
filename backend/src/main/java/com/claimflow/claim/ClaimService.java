package com.claimflow.claim;

import com.claimflow.category.ExpenseCategory;
import com.claimflow.category.ExpenseCategoryRepository;
import com.claimflow.claim.dto.ClaimDetailResponse;
import com.claimflow.claim.dto.ClaimSummaryResponse;
import com.claimflow.claim.dto.CreateClaimRequest;
import com.claimflow.claim.dto.LineItemRequest;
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
// Lombok generates a constructor for all final fields -> constructor injection
@RequiredArgsConstructor
// default for every method: read-only transaction (lets Hibernate skip dirty-checking)
@Transactional(readOnly = true)
public class ClaimService {

    private final ClaimRepository claimRepository;
    private final ClaimStatusHistoryRepository historyRepository;
    private final UserRepository userRepository;
    private final ExpenseCategoryRepository categoryRepository;

    // write method: overrides with a read-write transaction
    @Transactional
    public ClaimDetailResponse create(Long userId, CreateClaimRequest request) {
        User employee = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User " + userId + " not found"));
        Map<Long, ExpenseCategory> categories = loadActiveCategories(request.items());

        Claim claim = new Claim(employee, request.title());
        claim.setDescription(request.description());
        for (LineItemRequest item : request.items()) {
            claim.addItem(new ClaimLineItem(categories.get(item.categoryId()),
                    item.expenseDate(), item.amount(), item.description()));
        }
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
    public void deleteMine(Long userId, Long claimId) {
        Claim claim = findOwnedClaim(userId, claimId);
        if (claim.getStatus() != ClaimStatus.DRAFT) {
            throw new ConflictException("Only draft claims can be deleted");
        }
        // the CF-3 decision: a claim with audit history was submitted once and must be kept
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
}