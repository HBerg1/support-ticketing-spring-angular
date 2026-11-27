package io.github.hberg1.supportticketing.ticket;

import io.github.hberg1.supportticketing.common.AuthUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService service;

    public TicketController(TicketService service) {
        this.service = service;
    }

    @GetMapping
    TicketPage list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) TicketStatus status,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {
        return service.list(AuthUser.from(jwt), new TicketFilter(status, priority, assigneeId, q, null), page, size,
                sort);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    TicketResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TicketCreate request) {
        return service.create(AuthUser.from(jwt), request);
    }

    @GetMapping("/{ticketId}")
    TicketResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId) {
        return service.get(AuthUser.from(jwt), ticketId);
    }

    @PatchMapping("/{ticketId}")
    TicketResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId,
            @Valid @RequestBody TicketUpdate request) {
        return service.update(AuthUser.from(jwt), ticketId, request);
    }

    @PutMapping("/{ticketId}/assignee")
    @PreAuthorize("hasAnyRole('AGENT', 'ADMIN')")
    TicketResponse assign(@AuthenticationPrincipal Jwt jwt, @PathVariable Long ticketId,
            @RequestBody AssignRequest request) {
        return service.assign(AuthUser.from(jwt), ticketId, request.assigneeId());
    }

    @DeleteMapping("/{ticketId}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long ticketId) {
        service.delete(ticketId);
    }
}
