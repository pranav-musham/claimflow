package com.claimflow.security;

import com.claimflow.auth.LoginResponse;
import com.claimflow.user.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class TokenService {

    // checked by JwtConfig's decoder: tokens from any other issuer are rejected
    public static final String ISSUER = "claimflow";

    private final JwtEncoder encoder;
    private final Duration ttl;

    // ttl comes from application.yml (claimflow.jwt.ttl: PT1H); Spring converts "PT1H" to a Duration
    public TokenService(JwtEncoder encoder, @Value("${claimflow.jwt.ttl}") Duration ttl) {
        this.encoder = encoder;
        this.ttl = ttl;
    }

    public LoginResponse issue(User user) {
        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                // subject = the stable user id (emails can change); ClaimController reads this
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                // SecurityConfig turns this into the authority ROLE_EMPLOYEE / ROLE_MANAGER / ROLE_ADMIN
                .claim("role", user.getRole().name())
                .build();

        // must match the algorithm in JwtConfig's decoder (HS256)
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", ttl.toSeconds());
    }
}