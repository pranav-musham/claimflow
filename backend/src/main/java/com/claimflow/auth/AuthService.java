package com.claimflow.auth;

import com.claimflow.common.exception.ConflictException;
import com.claimflow.user.Role;
import com.claimflow.user.User;
import com.claimflow.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;   // the BCrypt bean from SecurityConfig

    @Transactional
    public UserResponse register(RegisterRequest request) {
        // store one canonical form: " Alice@Test.com " -> "alice@test.com"
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        // fast path: a friendly 409 for the common case
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Email is already registered");
        }

        User user = new User(email,
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                Role.EMPLOYEE);

        try {
            // saveAndFlush so a unique-index violation happens HERE, inside the try
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // race: two requests passed the exists-check at the same time.
            // The unique index on LOWER(email) from V1 is the real guarantee.
            throw new ConflictException("Email is already registered");
        }
        return UserResponse.from(user);
    }
}