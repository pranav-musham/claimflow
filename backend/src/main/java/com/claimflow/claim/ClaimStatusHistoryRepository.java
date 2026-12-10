package com.claimflow.claim;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimStatusHistoryRepository extends JpaRepository<ClaimStatusHistory, Long> {

    List<ClaimStatusHistory> findByClaimIdOrderByChangedAtAsc(Long claimId);

    boolean existsByClaimId(Long claimId);
}