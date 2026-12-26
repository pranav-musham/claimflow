package com.claimflow.admin;

import com.claimflow.user.Role;
import com.claimflow.user.User;

public record AdminUserResponse(Long id, String email, String fullName, Role role,
                                Long managerId, String managerName, boolean enabled) {

    public static AdminUserResponse from(User u) {
        User m = u.getManager();
        return new AdminUserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getRole(),
                m == null ? null : m.getId(),
                m == null ? null : m.getFullName(),
                u.isEnabled());
    }
}