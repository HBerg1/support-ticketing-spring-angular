package io.github.hberg1.supportticketing.comment;

import io.github.hberg1.supportticketing.common.AuthUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tickets/{ticketId}/comments")
public class CommentController {

    private final CommentService service;

    public CommentController(CommentService service) {
        this.service = service;
    }

    @GetMapping
    List<CommentResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        return service.list(AuthUser.from(jwt), ticketId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CommentResponse add(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId,
            @Valid @RequestBody CommentCreate request) {
        return service.add(AuthUser.from(jwt), ticketId, request);
    }
}
