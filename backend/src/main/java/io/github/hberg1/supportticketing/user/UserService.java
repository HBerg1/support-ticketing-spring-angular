package io.github.hberg1.supportticketing.user;

import io.github.hberg1.supportticketing.common.AuthUser;
import io.github.hberg1.supportticketing.common.ForbiddenException;
import io.github.hberg1.supportticketing.common.NotFoundException;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class UserService {

    private final UserRepository users;

    public UserService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list(Role role) {
        Sort sort = Sort.by("displayName", "id");
        List<User> found = role == null ? users.findAll(sort) : users.findByRole(role, sort);
        return found.stream().map(UserResponse::from).toList();
    }

    /** Un administrateur ne peut pas changer son propre rôle : il reste ainsi toujours au moins un admin. */
    public UserResponse changeRole(AuthUser actor, Long id, Role role) {
        User user = users.findById(id).orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
        if (user.getId().equals(actor.id()) && user.getRole() != role) {
            throw new ForbiddenException("Un administrateur ne peut pas modifier son propre rôle");
        }
        user.setRole(role);
        return UserResponse.from(users.saveAndFlush(user));
    }
}
