package com.claimflow.admin;

import com.claimflow.common.web.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

// role check (ADMIN) is in SecurityConfig
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @GetMapping
    public PageResponse<AdminUserResponse> list(
            @PageableDefault(size = 50, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return adminUserService.list(pageable);
    }

    @PatchMapping("/{id}")
    public AdminUserResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                    @RequestBody UpdateUserRequest request) {
        return adminUserService.update(Long.valueOf(jwt.getSubject()), id, request);
    }
}