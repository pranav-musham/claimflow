package com.claimflow.admin;

import com.claimflow.common.exception.BadRequestException;
import com.claimflow.common.exception.ConflictException;
import com.claimflow.common.exception.NotFoundException;
import com.claimflow.common.web.PageResponse;
import com.claimflow.user.Role;
import com.claimflow.user.User;
import com.claimflow.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminUserService {

    private final UserRepository userRepository;

    public PageResponse<AdminUserResponse> list(Pageable pageable) {
        Page<AdminUserResponse> page = userRepository.findAllWithManager(pageable)
                .map(AdminUserResponse::from);
        return PageResponse.from(page);
    }

    @Transactional
    public AdminUserResponse update(Long adminId, Long userId, UpdateUserRequest req) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User " + userId + " not found"));

        // --- lockout protection: an admin can't remove their own admin powers ---
        boolean self = user.getId().equals(adminId);
        if (self && req.role() != null && req.role() != Role.ADMIN) {
            throw new ConflictException("You cannot change your own role");
        }
        if (self && Boolean.FALSE.equals(req.enabled())) {
            throw new ConflictException("You cannot disable your own account");
        }

        // --- role ---
        if (req.role() != null && req.role() != user.getRole()) {
            // someone with direct reports must stay a manager, or their team has no approver
            if (user.getRole() == Role.MANAGER && req.role() == Role.EMPLOYEE
                    && userRepository.existsByManagerId(user.getId())) {
                throw new ConflictException("Reassign this manager's direct reports before demoting them");
            }
            user.setRole(req.role());
        }

        // --- manager ---
        if (Boolean.TRUE.equals(req.removeManager())) {
            user.setManager(null);
        } else if (req.managerId() != null) {
            user.setManager(validManagerFor(user, req.managerId()));
        }

        // --- enabled ---
        if (req.enabled() != null) {
            user.setEnabled(req.enabled());
        }

        userRepository.flush();      // surface DB constraint errors here, inside the transaction
        return AdminUserResponse.from(user);
    }

    private User validManagerFor(User user, Long managerId) {
        if (managerId.equals(user.getId())) {
            throw new BadRequestException("A user cannot be their own manager");
        }
        User manager = userRepository.findById(managerId)
                .orElseThrow(() -> new BadRequestException("Manager " + managerId + " not found"));
        if (manager.getRole() != Role.MANAGER) {
            throw new BadRequestException("The new manager must have the MANAGER role");
        }
        // Cycle check: walk up from the new manager. If we reach the user, it's a loop
        // (e.g. making Alice's report into Alice's manager). `seen` guards against bad data.
        Set<Long> seen = new HashSet<>();
        for (User m = manager; m != null && seen.add(m.getId()); m = m.getManager()) {
            if (m.getId().equals(user.getId())) {
                throw new ConflictException("This change would create a reporting cycle");
            }
        }
        return manager;
    }
}