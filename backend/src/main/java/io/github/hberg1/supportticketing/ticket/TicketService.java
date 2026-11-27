package io.github.hberg1.supportticketing.ticket;

import io.github.hberg1.supportticketing.common.AuthUser;
import io.github.hberg1.supportticketing.common.BadRequestException;
import io.github.hberg1.supportticketing.common.ConflictException;
import io.github.hberg1.supportticketing.common.ForbiddenException;
import io.github.hberg1.supportticketing.common.NotFoundException;
import io.github.hberg1.supportticketing.user.Role;
import io.github.hberg1.supportticketing.user.User;
import io.github.hberg1.supportticketing.user.UserRepository;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TicketService {

    private final TicketRepository tickets;
    private final UserRepository users;

    public TicketService(TicketRepository tickets, UserRepository users) {
        this.tickets = tickets;
        this.users = users;
    }

    private static final Set<String> SORTABLE = Set.of("id", "createdAt", "updatedAt", "title", "status", "priority");

    @Transactional(readOnly = true)
    public TicketPage list(AuthUser user, TicketFilter filter, int page, int size, String sort) {
        TicketFilter effective = new TicketFilter(filter.status(), filter.priority(), filter.assigneeId(), filter.q(),
                user.isStaff() ? null : user.id());
        Pageable pageable = PageRequest.of(page, size, parseSort(sort));
        return TicketPage.from(tickets.findAll(effective.toSpecification(), pageable).map(TicketResponse::from));
    }

    private static Sort parseSort(String sort) {
        String[] parts = sort.split(",", -1);
        String field = parts[0].trim();
        String direction = parts.length > 1 ? parts[1].trim().toLowerCase() : "asc";
        if (parts.length > 2 || !SORTABLE.contains(field) || !(direction.equals("asc") || direction.equals("desc"))) {
            throw new BadRequestException("Tri invalide : champs autorisés " + SORTABLE + ", sens asc ou desc");
        }
        Sort.Direction dir = Sort.Direction.fromString(direction);
        // priority et status se trient par gravité / avancement, pas par ordre alphabétique.
        String property = switch (field) {
            case "priority" -> "priorityRank";
            case "status" -> "statusRank";
            default -> field;
        };
        Sort main = Sort.by(dir, property);
        return field.equals("id") ? main : main.and(Sort.by(dir, "id"));
    }

    public TicketResponse create(AuthUser user, TicketCreate request) {
        User requester = users.getReferenceById(user.id());
        Ticket ticket = new Ticket(request.title().trim(), request.description().trim(), request.priority(),
                requester);
        return TicketResponse.from(tickets.save(ticket));
    }

    @Transactional(readOnly = true)
    public TicketResponse get(AuthUser user, Long id) {
        return TicketResponse.from(findVisible(user, id));
    }

    public TicketResponse update(AuthUser user, Long id, TicketUpdate request) {
        Ticket ticket = findVisible(user, id);
        if (user.isStaff()) {
            applyStatus(user, ticket, request.status());
            if (request.priority() != null) {
                ticket.setPriority(request.priority());
            }
        } else {
            if (request.status() != null || request.priority() != null) {
                throw new ForbiddenException("Un demandeur ne peut modifier ni le statut ni la priorité");
            }
            if (ticket.getStatus() != TicketStatus.OPEN) {
                throw new ForbiddenException("Un ticket n'est modifiable par son demandeur que s'il est OPEN");
            }
        }
        if (request.title() != null) {
            ticket.setTitle(request.title().trim());
        }
        if (request.description() != null) {
            ticket.setDescription(request.description().trim());
        }
        return TicketResponse.from(tickets.saveAndFlush(ticket));
    }

    /**
     * Assigne un AGENT ou ADMIN ; un ticket OPEN passe alors en IN_PROGRESS.
     * null = désassigner : un ticket IN_PROGRESS redevient OPEN.
     */
    public TicketResponse assign(AuthUser user, Long id, Long assigneeId) {
        Ticket ticket = findVisible(user, id);
        if (assigneeId == null) {
            ticket.setAssignee(null);
            // Symétrique de l'assignation : plus personne dessus, un ticket en cours redevient ouvert.
            if (ticket.getStatus() == TicketStatus.IN_PROGRESS) {
                ticket.setStatus(TicketStatus.OPEN);
            }
        } else {
            User assignee = users.findById(assigneeId)
                    .orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
            if (assignee.getRole() == Role.REQUESTER) {
                throw new ConflictException("Seul un agent ou un administrateur peut être assigné");
            }
            ticket.setAssignee(assignee);
            if (ticket.getStatus() == TicketStatus.OPEN) {
                ticket.setStatus(TicketStatus.IN_PROGRESS);
            }
        }
        return TicketResponse.from(tickets.saveAndFlush(ticket));
    }

    public void delete(Long id) {
        Ticket ticket = tickets.findById(id).orElseThrow(() -> new NotFoundException("Ticket introuvable"));
        tickets.delete(ticket);
    }

    /** Ticket visible par l'utilisateur ; sinon 404 (jamais 403) pour ne pas révéler son existence. */
    public Ticket findVisible(AuthUser user, Long id) {
        Ticket ticket = tickets.findById(id).orElseThrow(() -> new NotFoundException("Ticket introuvable"));
        if (!user.isStaff() && !ticket.getRequester().getId().equals(user.id())) {
            throw new NotFoundException("Ticket introuvable");
        }
        return ticket;
    }

    private void applyStatus(AuthUser user, Ticket ticket, TicketStatus target) {
        TicketStatus current = ticket.getStatus();
        if (target == null || target == current) {
            return;
        }
        if (!TicketTransitions.isAllowed(current, target)) {
            throw new ConflictException("Transition de statut interdite : " + current + " -> " + target);
        }
        if (TicketTransitions.adminOnly(current, target) && !user.isAdmin()) {
            throw new ForbiddenException("Rouvrir un ticket CLOSED est réservé aux administrateurs");
        }
        ticket.setStatus(target);
    }
}
