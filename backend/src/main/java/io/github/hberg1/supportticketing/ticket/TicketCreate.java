package io.github.hberg1.supportticketing.ticket;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TicketCreate(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 5000) String description,
        Priority priority) {
}
