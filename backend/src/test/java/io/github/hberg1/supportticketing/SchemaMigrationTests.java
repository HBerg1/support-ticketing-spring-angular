package io.github.hberg1.supportticketing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.hberg1.supportticketing.comment.Comment;
import io.github.hberg1.supportticketing.comment.CommentRepository;
import io.github.hberg1.supportticketing.ticket.Priority;
import io.github.hberg1.supportticketing.ticket.Ticket;
import io.github.hberg1.supportticketing.ticket.TicketRepository;
import io.github.hberg1.supportticketing.ticket.TicketStatus;
import io.github.hberg1.supportticketing.user.Role;
import io.github.hberg1.supportticketing.user.User;
import io.github.hberg1.supportticketing.user.UserRepository;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
class SchemaMigrationTests {

    @Autowired
    private DataSource dataSource;
    @Autowired
    private UserRepository users;
    @Autowired
    private TicketRepository tickets;
    @Autowired
    private CommentRepository comments;

    @Test
    void migrationCreeLesTables() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_schema = 'public'", String.class);
        assertThat(tables).contains("users", "tickets", "comments", "flyway_schema_history");
        Integer applied = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where success", Integer.class);
        assertThat(applied).isGreaterThanOrEqualTo(1);
    }

    @Test
    void entitesPersistentEtSeRelisent() {
        User u = users.save(new User("schema-a@example.com", "hash", "A", Role.REQUESTER));
        Ticket t = tickets.save(new Ticket("Titre", "Desc", null, u));
        comments.save(new Comment(t, u, "Bonjour"));

        Ticket relu = tickets.findById(t.getId()).orElseThrow();
        assertThat(relu.getStatus()).isEqualTo(TicketStatus.OPEN);
        assertThat(relu.getPriority()).isEqualTo(Priority.MEDIUM);
        assertThat(comments.findByTicketIdOrderByCreatedAtAscIdAsc(t.getId())).hasSize(1);
    }

    @Test
    void emailUnique() {
        users.saveAndFlush(new User("schema-b@example.com", "hash", "B", Role.REQUESTER));
        User doublon = new User("schema-b@example.com", "hash", "B2", Role.REQUESTER);
        assertThatThrownBy(() -> users.saveAndFlush(doublon)).isInstanceOf(DataIntegrityViolationException.class);
    }
}
