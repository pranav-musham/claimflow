package com.claimflow.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    // CF-15: does this user still have direct reports?
    boolean existsByManagerId(Long managerId);

    // CF-15 admin list: load each user's manager in the same query (no N+1 on managerName)
    @EntityGraph(attributePaths = "manager")
    @Query("select u from User u")
    Page<User> findAllWithManager(Pageable pageable);
}