package io.github.hberg1.supportticketing.user;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "User")
public record UserResponse(Long id, String email, String displayName, Role role) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole());
    }
}
