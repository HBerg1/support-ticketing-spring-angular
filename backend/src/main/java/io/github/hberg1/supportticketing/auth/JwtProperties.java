package io.github.hberg1.supportticketing.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Le démarrage échoue si la clé fait moins de 32 caractères. */
@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(
        @NotBlank @Size(min = 32, message = "JWT_SECRET doit faire au moins 32 caractères") String secret,
        @Positive long expiresIn) {
}
