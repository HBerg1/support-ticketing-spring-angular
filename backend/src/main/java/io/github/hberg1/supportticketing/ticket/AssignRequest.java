package io.github.hberg1.supportticketing.ticket;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Le champ est obligatoire ; assigneeId null = désassigner. */
public record AssignRequest(@JsonProperty(required = true) Long assigneeId) {
}
