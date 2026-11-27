package io.github.hberg1.supportticketing.ticket;

import static io.github.hberg1.supportticketing.ticket.TicketStatus.CLOSED;
import static io.github.hberg1.supportticketing.ticket.TicketStatus.IN_PROGRESS;
import static io.github.hberg1.supportticketing.ticket.TicketStatus.OPEN;
import static io.github.hberg1.supportticketing.ticket.TicketStatus.RESOLVED;

import java.util.Map;
import java.util.Set;

/** Règles de changement de statut (SPEC §2). */
public final class TicketTransitions {

    private static final Map<TicketStatus, Set<TicketStatus>> ALLOWED = Map.of(
            OPEN, Set.of(IN_PROGRESS),
            IN_PROGRESS, Set.of(RESOLVED),
            RESOLVED, Set.of(CLOSED, IN_PROGRESS),
            CLOSED, Set.of(OPEN));

    private TicketTransitions() {
    }

    /** Transition prévue par la SPEC (indépendamment du rôle). */
    public static boolean isAllowed(TicketStatus from, TicketStatus to) {
        return ALLOWED.get(from).contains(to);
    }

    /** Transition réservée aux administrateurs. */
    public static boolean adminOnly(TicketStatus from, TicketStatus to) {
        return from == CLOSED && to == OPEN;
    }
}
