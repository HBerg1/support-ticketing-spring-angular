package io.github.hberg1.supportticketing.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.hberg1.supportticketing.user.Role;
import io.github.hberg1.supportticketing.user.UserRepository;
import org.junit.jupiter.api.Test;

class AdminInitializerTests {

    private final UserRepository users = mock(UserRepository.class);
    private final AuthService auth = mock(AuthService.class);

    @Test
    void variablesVidesNeCreentRien() {
        new AdminInitializer(new AdminProperties("", ""), users, auth).run(null);
        verify(auth, never()).createUser(any(), any(), any(), any());
    }

    @Test
    void adminDejaPresentNEstPasRecree() {
        when(users.existsByEmail("a@b.c")).thenReturn(true);
        new AdminInitializer(new AdminProperties("A@b.c", "motdepasse1"), users, auth).run(null);
        verify(auth, never()).createUser(any(), any(), any(), any());
    }

    @Test
    void adminAbsentEstCree() {
        new AdminInitializer(new AdminProperties("a@b.c", "motdepasse1"), users, auth).run(null);
        verify(auth).createUser("a@b.c", "motdepasse1", "Administrateur", Role.ADMIN);
    }
}
