package io.github.hberg1.supportticketing.ticket;

import io.swagger.v3.oas.annotations.media.Schema;
import io.github.hberg1.supportticketing.user.UserSummary;
import java.time.Instant;

@Schema(name = "Ticket")
public record TicketResponse(Long id, String title, String description, TicketStatus status, Priority priority,
        UserSummary requester, UserSummary assignee, Instant createdAt, Instant updatedAt) {

    public static TicketResponse from(Ticket t) {
        return new TicketResponse(t.getId(), t.getTitle(), t.getDescription(), t.getStatus(), t.getPriority(),
                UserSummary.from(t.getRequester()), UserSummary.from(t.getAssignee()), t.getCreatedAt(),
                t.getUpdatedAt());
    }
}
