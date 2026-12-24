package com.claimflow.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordEncoderTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void hashIsNotThePasswordAndVerifies() {
        String hash = encoder.encode("s3cret!");
        assertThat(hash).isNotEqualTo("s3cret!").startsWith("$2a$");
        assertThat(encoder.matches("s3cret!", hash)).isTrue();
        assertThat(encoder.matches("wrong", hash)).isFalse();
    }

    @Test
    void samePasswordGivesDifferentHashes() {
        // a random salt per hash: two users with the same password get different hashes
        assertThat(encoder.encode("same")).isNotEqualTo(encoder.encode("same"));
    }
}