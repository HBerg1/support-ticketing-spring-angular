package io.github.hberg1.supportticketing.auth;

import io.github.hberg1.supportticketing.user.Role;
import io.github.hberg1.supportticketing.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Crée l'admin initial depuis ADMIN_EMAIL / ADMIN_PASSWORD s'il n'existe pas ; rien si vides. */
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(AdminInitializer.class);

    private final AdminProperties properties;
    private final UserRepository users;
    private final AuthService auth;

    public AdminInitializer(AdminProperties properties, UserRepository users, AuthService auth) {
        this.properties = properties;
        this.users = users;
        this.auth = auth;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.configured()) {
            return;
        }
        if (users.existsByEmail(AuthService.normalizeEmail(properties.email()))) {
            return;
        }
        if (properties.password().length() < 8) {
            throw new IllegalStateException("ADMIN_PASSWORD doit faire au moins 8 caractères");
        }
        auth.createUser(properties.email(), properties.password(), "Administrateur", Role.ADMIN);
        LOG.info("Administrateur initial créé");
    }
}
