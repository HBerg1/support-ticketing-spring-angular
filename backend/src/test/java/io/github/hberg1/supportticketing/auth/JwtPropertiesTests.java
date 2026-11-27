package io.github.hberg1.supportticketing.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class JwtPropertiesTests {

    @Configuration
    @EnableConfigurationProperties(JwtProperties.class)
    static class Config {
    }

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(Config.class);

    @Test
    void cleTropCourteRefuseLeDemarrage() {
        runner.withPropertyValues("app.jwt.secret=trop-court", "app.jwt.expires-in=3600")
                .run(ctx -> assertThat(ctx).hasFailed());
    }

    @Test
    void cleAbsenteRefuseLeDemarrage() {
        runner.withPropertyValues("app.jwt.secret=", "app.jwt.expires-in=3600")
                .run(ctx -> assertThat(ctx).hasFailed());
    }

    @Test
    void cleDe32CaracteresAccepte() {
        runner.withPropertyValues("app.jwt.secret=" + "x".repeat(32), "app.jwt.expires-in=3600")
                .run(ctx -> assertThat(ctx).hasNotFailed());
    }
}
