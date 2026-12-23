package com.campus.lostfound.dto;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMs,
        UserProfileResponse user
) {
}
