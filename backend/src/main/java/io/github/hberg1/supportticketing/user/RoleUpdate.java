package io.github.hberg1.supportticketing.user;

import jakarta.validation.constraints.NotNull;

public record RoleUpdate(@NotNull Role role) {
}
