package com.claimflow.claim;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ClaimStatusHistoryRepository extends JpaRepository<ClaimStatusHistory, Long> {

    boolean existsByClaimId(Long claimId);

    // join fetch changedBy: we show the actor's name, so load it in the same query (no N+1).
    // order by id, not changedAt: two changes in the same millisecond still sort correctly.
    @Query("""
           select h from ClaimStatusHistory h
           join fetch h.changedBy
           where h.claim.id = :claimId
           order by h.id
           """)
    List<ClaimStatusHistory> findTimeline(@Param("claimId") Long claimId);
}