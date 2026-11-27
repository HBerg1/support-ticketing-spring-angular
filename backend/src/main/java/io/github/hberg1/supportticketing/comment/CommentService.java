package io.github.hberg1.supportticketing.comment;

import io.github.hberg1.supportticketing.common.AuthUser;
import io.github.hberg1.supportticketing.ticket.Ticket;
import io.github.hberg1.supportticketing.ticket.TicketService;
import io.github.hberg1.supportticketing.user.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CommentService {

    private final CommentRepository comments;
    private final TicketService tickets;
    private final UserRepository users;

    public CommentService(CommentRepository comments, TicketService tickets, UserRepository users) {
        this.comments = comments;
        this.tickets = tickets;
        this.users = users;
    }

    /** Un demandeur n'accède qu'à ses tickets : sinon 404, comme pour le ticket lui-même. */
    @Transactional(readOnly = true)
    public List<CommentResponse> list(AuthUser user, Long ticketId) {
        Ticket ticket = tickets.findVisible(user, ticketId);
        return comments.findByTicketIdOrderByCreatedAtAscIdAsc(ticket.getId()).stream()
                .map(CommentResponse::from).toList();
    }

    public CommentResponse add(AuthUser user, Long ticketId, CommentCreate request) {
        Ticket ticket = tickets.findVisible(user, ticketId);
        Comment comment = new Comment(ticket, users.getReferenceById(user.id()), request.body().trim());
        return CommentResponse.from(comments.save(comment));
    }
}
