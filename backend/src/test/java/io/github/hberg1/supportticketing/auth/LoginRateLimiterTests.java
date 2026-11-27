package io.github.hberg1.supportticketing.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.hberg1.supportticketing.common.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginRateLimiterTests {

    /** Horloge réglable à la main. */
    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-11-27T10:00:00Z");

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MutableClock clock = new MutableClock();
    private final LoginRateLimiter limiter = new LoginRateLimiter(new LoginRateLimitProperties(3, 60), clock);

    @Test
    void refuseApresLaLimitePourUneMemeIp() {
        limiter.check("1.1.1.1", "a@test.local");
        limiter.check("1.1.1.1", "b@test.local");
        limiter.check("1.1.1.1", "c@test.local");
        assertThatThrownBy(() -> limiter.check("1.1.1.1", "d@test.local"))
                .isInstanceOf(TooManyRequestsException.class)
                .extracting(e -> ((TooManyRequestsException) e).retryAfterSeconds())
                .isEqualTo(60L);
    }

    @Test
    void refuseApresLaLimitePourUnMemeCompteDepuisDesIpDifferentes() {
        limiter.check("1.1.1.1", "cible@test.local");
        limiter.check("2.2.2.2", "cible@test.local");
        limiter.check("3.3.3.3", "CIBLE@test.local ");
        assertThatThrownBy(() -> limiter.check("4.4.4.4", "cible@test.local"))
                .isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void lesAutresIpEtComptesRestentAutorises() {
        for (int i = 0; i < 3; i++) {
            limiter.check("1.1.1.1", "a@test.local");
        }
        assertThatCode(() -> limiter.check("9.9.9.9", "autre@test.local")).doesNotThrowAnyException();
    }

    @Test
    void autoriseDeNouveauQuandLaFenetreEstPassee() {
        for (int i = 0; i < 3; i++) {
            limiter.check("1.1.1.1", "a" + i + "@test.local");
        }
        clock.advance(Duration.ofSeconds(61));
        assertThatCode(() -> limiter.check("1.1.1.1", "a@test.local")).doesNotThrowAnyException();
    }

    @Test
    void leDelaiIndiqueDiminueAvecLeTemps() {
        for (int i = 0; i < 3; i++) {
            limiter.check("1.1.1.1", "a" + i + "@test.local");
        }
        clock.advance(Duration.ofSeconds(45));
        assertThatThrownBy(() -> limiter.check("1.1.1.1", "x@test.local"))
                .isInstanceOf(TooManyRequestsException.class)
                .satisfies(e -> assertThat(((TooManyRequestsException) e).retryAfterSeconds()).isEqualTo(15L));
    }

    @Test
    void lesTentativesRefuseesNeProlongentPasLeBlocage() {
        for (int i = 0; i < 3; i++) {
            limiter.check("1.1.1.1", "a" + i + "@test.local");
        }
        for (int i = 0; i < 5; i++) {
            clock.advance(Duration.ofSeconds(10));
            assertThatThrownBy(() -> limiter.check("1.1.1.1", "x@test.local"))
                    .isInstanceOf(TooManyRequestsException.class);
        }
        clock.advance(Duration.ofSeconds(11));
        assertThatCode(() -> limiter.check("1.1.1.1", "x@test.local")).doesNotThrowAnyException();
    }
}
