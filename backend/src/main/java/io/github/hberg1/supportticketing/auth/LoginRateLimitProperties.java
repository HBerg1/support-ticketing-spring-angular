package io.github.hberg1.supportticketing.auth;

import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/** Limite de connexion : {@code maxAttempts} par fenêtre de {@code windowSeconds}, par IP et par compte. */
@Validated
@ConfigurationProperties("app.login-rate-limit")
public record LoginRateLimitProperties(
        @DefaultValue("10") @Positive int maxAttempts,
        @DefaultValue("60") @Positive long windowSeconds) {
}
