package io.github.hberg1.supportticketing.auth;

import io.github.hberg1.supportticketing.common.BadRequestException;
import io.github.hberg1.supportticketing.common.ConflictException;
import io.github.hberg1.supportticketing.common.NotFoundException;
import io.github.hberg1.supportticketing.user.Role;
import io.github.hberg1.supportticketing.user.User;
import io.github.hberg1.supportticketing.user.UserRepository;
import io.github.hberg1.supportticketing.user.UserResponse;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final TokenService tokens;
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder encoder, TokenService tokens) {
        this.users = users;
        this.encoder = encoder;
        this.tokens = tokens;
        this.dummyHash = encoder.encode("mot-de-passe-factice");
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public UserResponse register(RegisterRequest request) {
        return UserResponse.from(createUser(request.email(), request.password(), request.displayName(),
                Role.REQUESTER));
    }

    /** Crée un utilisateur ; utilisé aussi pour l'admin initial. */
    public User createUser(String email, String password, String displayName, Role role) {
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new BadRequestException("Mot de passe trop long (72 octets maximum)");
        }
        String normalized = normalizeEmail(email);
        if (users.existsByEmail(normalized)) {
            throw new ConflictException("Cet e-mail est déjà utilisé");
        }
        try {
            return users.saveAndFlush(new User(normalized, encoder.encode(password), displayName.trim(), role));
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("Cet e-mail est déjà utilisé");
        }
    }

    public AuthResponse login(LoginRequest request) {
        User user = users.findByEmail(normalizeEmail(request.email())).orElse(null);
        // Même coût de calcul que l'utilisateur existe ou non.
        String hash = user == null ? dummyHash : user.getPasswordHash();
        boolean tooLong = request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES;
        boolean ok = !tooLong && encoder.matches(request.password(), hash);
        if (user == null || !ok) {
            throw new BadCredentialsException("Identifiants invalides");
        }
        return new AuthResponse(tokens.issue(user), "Bearer", tokens.expiresIn(), UserResponse.from(user));
    }

    public UserResponse currentUser(Long id) {
        return users.findById(id).map(UserResponse::from)
                .orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
    }
}
