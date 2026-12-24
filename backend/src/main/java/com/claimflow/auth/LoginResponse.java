package com.claimflow.auth;

// expiresIn is in seconds (the OAuth 2 convention)
public record LoginResponse(String accessToken, String tokenType, long expiresIn) {}