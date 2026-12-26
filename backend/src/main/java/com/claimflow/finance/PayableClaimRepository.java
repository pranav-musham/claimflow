package com.claimflow.finance;

import com.claimflow.claim.Claim;
import com.claimflow.claim.ClaimStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

// Read-only query repository for the finance feature.
// Extends the bare Repository (not JpaRepository), so it exposes ONLY this query: no save/delete.
public interface PayableClaimRepository extends Repository<Claim, Long> {

    // "Who approved it and when" lives in the audit trail, so join the APPROVED history row.
    // A claim can only reach APPROVED once (APPROVED -> PAID is the only way out),
    // so there's exactly one such row per claim and the sum isn't multiplied.
    @Query(value = """
            select new com.claimflow.finance.PayableClaimResponse(
                c.id, e.fullName, a.fullName, c.title, sum(i.amount), h.changedAt)
            from Claim c
                join c.employee e
                join ClaimStatusHistory h on h.claim = c and h.toStatus = :status
                join h.changedBy a
                left join c.items i
            where c.status = :status
            group by c.id, e.fullName, a.fullName, c.title, h.changedAt
            order by h.changedAt, c.id
            """,
            countQuery = "select count(c) from Claim c where c.status = :status")
    Page<PayableClaimResponse> findPayable(@Param("status") ClaimStatus status, Pageable pageable);
}