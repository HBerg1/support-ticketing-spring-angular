package io.github.hberg1.supportticketing.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class TicketTransitionsTests {

    private static final Set<String> ALLOWED = Set.of("OPEN>IN_PROGRESS", "IN_PROGRESS>RESOLVED",
            "RESOLVED>CLOSED", "RESOLVED>IN_PROGRESS", "CLOSED>OPEN");

    @Test
    void seulesLesTransitionsDeLaSpecSontAutorisees() {
        for (TicketStatus from : TicketStatus.values()) {
            for (TicketStatus to : TicketStatus.values()) {
                assertThat(TicketTransitions.isAllowed(from, to))
                        .as(from + " -> " + to)
                        .isEqualTo(ALLOWED.contains(from + ">" + to));
            }
        }
    }

    @Test
    void seuleLaReouvertureDeClosedEstReserveeAuxAdmins() {
        for (TicketStatus from : TicketStatus.values()) {
            for (TicketStatus to : TicketStatus.values()) {
                assertThat(TicketTransitions.adminOnly(from, to))
                        .isEqualTo(from == TicketStatus.CLOSED && to == TicketStatus.OPEN);
            }
        }
    }
}
