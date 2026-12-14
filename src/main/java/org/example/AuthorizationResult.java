package org.example;

public record AuthorizationResult (
        String authorizationCode,
        String codeVerifier
) {}
