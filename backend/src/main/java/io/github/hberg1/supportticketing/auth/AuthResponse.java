package io.github.hberg1.supportticketing.auth;

import io.github.hberg1.supportticketing.user.UserResponse;

public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {
}
