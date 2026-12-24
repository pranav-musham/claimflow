package com.claimflow.auth;

import com.claimflow.user.Role;
import com.claimflow.user.User;

// the safe public view of a user: no passwordHash, ever
public record UserResponse(Long id, String email, String fullName, Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole());
    }
}