package io.github.hberg1.supportticketing.ticket;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.springframework.data.domain.Page;

@Schema(name = "TicketPage")
public record TicketPage(List<TicketResponse> content, int page, int size, long totalElements, int totalPages) {

    public static TicketPage from(Page<TicketResponse> p) {
        return new TicketPage(p.getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
    }
}
