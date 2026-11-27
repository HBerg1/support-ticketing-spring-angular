package io.github.hberg1.supportticketing;

import io.github.hberg1.supportticketing.auth.TokenService;
import io.github.hberg1.supportticketing.user.Role;
import io.github.hberg1.supportticketing.user.User;
import io.github.hberg1.supportticketing.user.UserRepository;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/** Crée des utilisateurs et des tokens pour les tests d'intégration. */
@Component
public class TestSupport {

    public record Account(User user, String bearer) {
    }

    private final AtomicInteger counter = new AtomicInteger();
    private final UserRepository users;
    private final TokenService tokens;

    public TestSupport(UserRepository users, TokenService tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    public Account account(Role role) {
        User u = users.save(new User("u" + counter.incrementAndGet() + "-" + System.nanoTime() + "@test.local",
                "hash-non-utilisable", role.name() + " test", role));
        return new Account(u, "Bearer " + tokens.issue(u));
    }
}
