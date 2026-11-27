package io.github.hberg1.supportticketing.user;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "UserSummary")
public record UserSummary(Long id, String displayName) {

    public static UserSummary from(User u) {
        return u == null ? null : new UserSummary(u.getId(), u.getDisplayName());
    }
}
