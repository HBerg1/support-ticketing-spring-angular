package io.github.hberg1.supportticketing.ticket;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Mise à jour partielle : un champ absent (null) n'est pas modifié. */
public record TicketUpdate(
        @Size(min = 1, max = 200) @Pattern(regexp = ".*\\S.*", message = "ne doit pas être vide") String title,
        @Size(min = 1, max = 5000) @Pattern(regexp = "(?s).*\\S.*", message = "ne doit pas être vide")
        String description,
        TicketStatus status,
        Priority priority) {
}
