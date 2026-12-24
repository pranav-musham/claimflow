package com.claimflow.auth;

import com.claimflow.common.exception.ConflictException;
import com.claimflow.common.exception.UnauthorizedException;
import com.claimflow.security.TokenService;
import com.claimflow.user.Role;
import com.claimflow.user.User;
import com.claimflow.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    // the BCrypt bean from SecurityConfig
    private final TokenService tokenService;
    private static final String DUMMY_HASH="$2a$10$7EqJtq98hPqEX7fNZaFWoO5uX0tMhW0P0lG8Fd4b5WYbZzY9QH1lK";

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

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Optional<User> found = userRepository.findByEmailIgnoreCase(email);

        // Always run BCrypt, even for unknown emails. Otherwise "unknown email" answers
        // in ~1 ms and "wrong password" in ~100 ms, and an attacker can tell them apart.
        String hash = found.map(User::getPasswordHash).orElse(DUMMY_HASH);
        boolean passwordOk = passwordEncoder.matches(request.password(), hash);

        // one message for every failure: don't reveal which part was wrong
        User user = found
                .filter(u -> passwordOk)
                .filter(User::isEnabled)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        return tokenService.issue(user);
    }
}