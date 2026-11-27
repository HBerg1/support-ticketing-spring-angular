package io.github.hberg1.supportticketing.comment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CommentCreate(@NotBlank @Size(max = 5000) String body) {
}
