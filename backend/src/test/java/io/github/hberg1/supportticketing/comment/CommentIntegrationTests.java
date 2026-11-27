package io.github.hberg1.supportticketing.comment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.hberg1.supportticketing.IntegrationTest;
import io.github.hberg1.supportticketing.TestSupport;
import io.github.hberg1.supportticketing.TestSupport.Account;
import io.github.hberg1.supportticketing.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
class CommentIntegrationTests {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TestSupport support;
    @Autowired
    private CommentRepository comments;

    private long createTicket(Account owner) throws Exception {
        String body = mvc.perform(post("/api/tickets").header("Authorization", owner.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"T\",\"description\":\"D\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int i = body.indexOf("\"id\":") + 5;
        int j = i;
        while (Character.isDigit(body.charAt(j))) {
            j++;
        }
        return Long.parseLong(body.substring(i, j));
    }

    private void comment(Account who, long ticketId, String body, int expected) throws Exception {
        mvc.perform(post("/api/tickets/" + ticketId + "/comments").header("Authorization", who.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"" + body + "\"}"))
                .andExpect(status().is(expected));
    }

    @Test
    void demandeurEtAgentCommententEtLisentEnOrdre() throws Exception {
        Account owner = support.account(Role.REQUESTER);
        Account agent = support.account(Role.AGENT);
        long id = createTicket(owner);
        mvc.perform(post("/api/tickets/" + id + "/comments").header("Authorization", owner.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"Premier\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ticketId").value(id))
                .andExpect(jsonPath("$.author.id").value(owner.user().getId()))
                .andExpect(jsonPath("$.createdAt").isString());
        comment(agent, id, "Deuxième", 201);
        mvc.perform(get("/api/tickets/" + id + "/comments").header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].body").value("Premier"))
                .andExpect(jsonPath("$[1].body").value("Deuxième"));
    }

    @Test
    void demandeurNeCommenteNiNeLitQueSesTickets() throws Exception {
        long id = createTicket(support.account(Role.REQUESTER));
        Account other = support.account(Role.REQUESTER);
        comment(other, id, "Intrus", 404);
        mvc.perform(get("/api/tickets/" + id + "/comments").header("Authorization", other.bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void ticketInexistantEn404() throws Exception {
        comment(support.account(Role.ADMIN), 999999999L, "x", 404);
    }

    @Test
    void commentaireInvalideEn400() throws Exception {
        Account owner = support.account(Role.REQUESTER);
        long id = createTicket(owner);
        comment(owner, id, "", 400);
        comment(owner, id, "   ", 400);
        comment(owner, id, "x".repeat(5001), 400);
    }

    @Test
    void commentairesNonModifiablesNiSupprimables() throws Exception {
        Account owner = support.account(Role.REQUESTER);
        long id = createTicket(owner);
        comment(owner, id, "Figé", 201);
        long commentId = comments.findByTicketIdOrderByCreatedAtAscIdAsc(id).get(0).getId();
        String url = "/api/tickets/" + id + "/comments/" + commentId;
        mvc.perform(put(url).header("Authorization", owner.bearer())).andExpect(status().is4xxClientError());
        mvc.perform(patch(url).header("Authorization", owner.bearer())).andExpect(status().is4xxClientError());
        mvc.perform(delete(url).header("Authorization", owner.bearer())).andExpect(status().is4xxClientError());
    }

    @Test
    void supprimerUnTicketSupprimeSesCommentaires() throws Exception {
        Account owner = support.account(Role.REQUESTER);
        Account admin = support.account(Role.ADMIN);
        long id = createTicket(owner);
        comment(owner, id, "A supprimer", 201);
        mvc.perform(delete("/api/tickets/" + id).header("Authorization", admin.bearer()))
                .andExpect(status().isNoContent());
        org.assertj.core.api.Assertions.assertThat(comments.findByTicketIdOrderByCreatedAtAscIdAsc(id)).isEmpty();
    }
}
