package com.claimflow.claim;

import com.claimflow.approval.ApprovalItemResponse;
import com.claimflow.claim.dto.ClaimSummaryResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    Page<Claim> findByEmployeeId(Long employeeId, Pageable pageable);

    // plain list: items load lazily -> causes N+1 (used by the CF-4 demo test)
    List<Claim> findByEmployeeIdOrderByIdAsc(Long employeeId);

    // same query, but loads items in the SAME query using a join
    @EntityGraph(attributePaths = "items")
    @Query("select c from Claim c where c.employee.id = :employeeId order by c.id")
    List<Claim> findAllWithItemsByEmployeeId(@Param("employeeId") Long employeeId);

    // one claim with its items AND each item's category (detail screen, no N+1)
    @EntityGraph(attributePaths = {"items", "items.category"})
    Optional<Claim> findWithItemsById(Long id);

    // list screen: the database computes each claim's total (projection query)
    @Query(value = """
            select new com.claimflow.claim.dto.ClaimSummaryResponse(
                c.id, c.title, c.status, sum(i.amount), c.createdAt, c.submittedAt)
            from Claim c left join c.items i
            where c.employee.id = :employeeId
            group by c.id, c.title, c.status, c.createdAt, c.submittedAt
            """,
            countQuery = "select count(c) from Claim c where c.employee.id = :employeeId")
    Page<ClaimSummaryResponse> findSummariesByEmployeeId(@Param("employeeId") Long employeeId,
                                                         Pageable pageable);

    // CF-13 manager's queue: SUBMITTED claims of direct reports, total computed by the database
    @Query(value = """
            select new com.claimflow.approval.ApprovalItemResponse(
                c.id, e.id, e.fullName, c.title, sum(i.amount), c.submittedAt)
            from Claim c join c.employee e left join c.items i
            where e.manager.id = :managerId and c.status = :status
            group by c.id, e.id, e.fullName, c.title, c.submittedAt
            """,
            countQuery = """
            select count(c) from Claim c
            where c.employee.manager.id = :managerId and c.status = :status
            """)
    Page<ApprovalItemResponse> findApprovalQueue(@Param("managerId") Long managerId,
                                                 @Param("status") ClaimStatus status,
                                                 Pageable pageable);
}
