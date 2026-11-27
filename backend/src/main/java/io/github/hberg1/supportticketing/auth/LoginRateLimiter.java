package io.github.hberg1.supportticketing.auth;

import io.github.hberg1.supportticketing.common.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Limite les tentatives de connexion : au plus {@code maxAttempts} par fenêtre glissante, pour une même
 * adresse IP et, séparément, pour un même compte (e-mail normalisé, même s'il n'existe pas). Le compteur est
 * en mémoire : il convient à une seule instance. Les tentatives refusées ne prolongent pas le blocage.
 */
@Component
public class LoginRateLimiter {

    private static final int PURGE_THRESHOLD = 10_000;

    private final int maxAttempts;
    private final Duration window;
    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();

    @Autowired
    public LoginRateLimiter(LoginRateLimitProperties properties) {
        this(properties, Clock.systemUTC());
    }

    LoginRateLimiter(LoginRateLimitProperties properties, Clock clock) {
        this.maxAttempts = properties.maxAttempts();
        this.window = Duration.ofSeconds(properties.windowSeconds());
        this.clock = clock;
    }

    /** Enregistre une tentative ; lève {@link TooManyRequestsException} si l'IP ou le compte a atteint la limite. */
    public void check(String ip, String email) {
        Instant now = clock.instant();
        if (attempts.size() > PURGE_THRESHOLD) {
            purge(now);
        }
        // L'IP d'abord : une IP déjà bloquée ne consomme pas le quota du compte visé.
        long retryAfter = register("ip:" + ip, now);
        if (retryAfter == 0) {
            retryAfter = register("acct:" + AuthService.normalizeEmail(email), now);
        }
        if (retryAfter > 0) {
            throw new TooManyRequestsException(retryAfter);
        }
    }

    /** Retourne 0 si la tentative est acceptée, sinon le nombre de secondes avant la prochaine possible. */
    private long register(String key, Instant now) {
        long[] retryAfter = {0};
        attempts.compute(key, (k, existing) -> {
            Deque<Instant> recent = existing == null ? new ArrayDeque<>() : existing;
            dropExpired(recent, now);
            if (recent.size() >= maxAttempts) {
                long millis = Duration.between(now, recent.peekFirst().plus(window)).toMillis();
                retryAfter[0] = Math.max(1, (millis + 999) / 1000);
            } else {
                recent.addLast(now);
            }
            return recent;
        });
        return retryAfter[0];
    }

    private void dropExpired(Deque<Instant> recent, Instant now) {
        Instant cutoff = now.minus(window);
        while (!recent.isEmpty() && !recent.peekFirst().isAfter(cutoff)) {
            recent.pollFirst();
        }
    }

    private void purge(Instant now) {
        for (String key : List.copyOf(attempts.keySet())) {
            attempts.computeIfPresent(key, (k, recent) -> {
                dropExpired(recent, now);
                return recent.isEmpty() ? null : recent;
            });
        }
    }
}
