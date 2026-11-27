package io.github.hberg1.supportticketing.ticket;

import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Critères de recherche de la liste des tickets. */
public record TicketFilter(TicketStatus status, Priority priority, Long assigneeId, String q, Long requesterId) {

    public Specification<Ticket> toSpecification() {
        Specification<Ticket> spec = (root, query, cb) -> cb.conjunction();
        if (requesterId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("requester").get("id"), requesterId));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (priority != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("priority"), priority));
        }
        if (assigneeId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("assignee").get("id"), assigneeId));
        }
        if (q != null && !q.isBlank()) {
            String pattern = "%" + escapeLike(q.trim().toLowerCase(Locale.ROOT)) + "%";
            // unaccent des deux côtés : « ecran » trouve « Écran » (migration V3).
            spec = spec.and((root, query, cb) -> cb.like(
                    cb.function("unaccent", String.class, cb.lower(root.get("title"))),
                    cb.function("unaccent", String.class, cb.literal(pattern)),
                    '\\'));
        }
        return spec;
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
