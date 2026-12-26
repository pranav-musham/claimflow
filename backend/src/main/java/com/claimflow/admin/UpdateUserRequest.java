package com.claimflow.admin;

import com.claimflow.user.Role;

// PATCH: every field is optional; null means "leave unchanged".
// JSON can't tell "null" from "absent", so clearing the manager needs its own flag.
public record UpdateUserRequest(Role role, Long managerId, Boolean removeManager, Boolean enabled) {}