package io.github.hberg1.supportticketing.comment;

import io.swagger.v3.oas.annotations.media.Schema;
import io.github.hberg1.supportticketing.user.UserSummary;
import java.time.Instant;

@Schema(name = "Comment")
public record CommentResponse(Long id, Long ticketId, UserSummary author, String body, Instant createdAt) {

    public static CommentResponse from(Comment c) {
        return new CommentResponse(c.getId(), c.getTicket().getId(), UserSummary.from(c.getAuthor()), c.getBody(),
                c.getCreatedAt());
    }
}
