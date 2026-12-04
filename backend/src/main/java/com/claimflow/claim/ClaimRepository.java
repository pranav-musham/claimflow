package com.claimflow.claim;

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

    List<Claim> findByEmployeeIdOrderByIdAsc(Long employeeId);

    @EntityGraph(attributePaths="items")
    @Query("select c from Claim c where c.employee.id =:employeeId order by c.id")
    List<Claim> findAllWithItemsByEmployeeId(@Param("employeeId") Long employeeId);

    @EntityGraph(attributePaths = "items")
    Optional<Claim> findWithItemsById(Long id);

}
