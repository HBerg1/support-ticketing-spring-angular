package io.github.hberg1.supportticketing.ticket;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class TicketIntegrationTests {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TestSupport support;

    private long create(Account owner) throws Exception {
        String body = mvc.perform(post("/api/tickets").header("Authorization", owner.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Imprimante HS\",\"description\":\"Ne répond plus\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.requester.id").value(owner.user().getId()))
                .andExpect(jsonPath("$.assignee").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        int i = body.indexOf("\"id\":") + 5;
        int j = i;
        while (Character.isDigit(body.charAt(j))) {
            j++;
        }
        return Long.parseLong(body.substring(i, j));
    }

    private void patchTicket(Account who, long id, String json, int expected) throws Exception {
        mvc.perform(patch("/api/tickets/" + id).header("Authorization", who.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().is(expected));
    }

    @Test
    void creationEtLecturePourLeProprietaire() throws Exception {
        Account owner = support.account(Role.REQUESTER);
        long id = create(owner);
        mvc.perform(get("/api/tickets/" + id).header("Authorization", owner.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Imprimante HS"))
                .andExpect(jsonPath("$.createdAt").isString());
    }

    @Test
    void creationInvalideEn400() throws Exception {
        Account owner = support.account(Role.REQUESTER);
        mvc.perform(post("/api/tickets").header("Authorization", owner.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\",\"description\":\"x\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sansTokenEn401() throws Exception {
        mvc.perform(get("/api/tickets/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void ticketDUnAutreDemandeurEn404JamaisEn403() throws Exception {
        long id = create(support.account(Role.REQUESTER));
        Account other = support.account(Role.REQUESTER);
        mvc.perform(get("/api/tickets/" + id).header("Authorization", other.bearer()))
                .andExpect(status().isNotFound());
        patchTicket(other, id, "{\"title\":\"pirate\"}", 404);
        mvc.perform(delete("/api/tickets/" + id).header("Authorization", other.bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void agentVoitTousLesTickets() throws Exception {
        long id = create(support.account(Role.REQUESTER));
        mvc.perform(get("/api/tickets/" + id).header("Authorization", support.account(Role.AGENT).bearer()))
                .andExpect(status().isOk());
    }

    @Test
    void ticketInexistantEn404() throws Exception {
        mvc.perform(get("/api/tickets/999999999").header("Authorization", support.account(Role.ADMIN).bearer()))
                .andExpect(status().isNotFound());
    }

    @Test
    void demandeurModifieTitreEtDescriptionSeulementSiOpen() throws Exception {
        Account owner = support.account(Role.REQUESTER);
        Account agent = support.account(Role.AGENT);
        long id = create(owner);
        patchTicket(owner, id, "{\"title\":\"Nouveau titre\",\"description\":\"Nouvelle desc\"}", 200);
        patchTicket(owner, id, "{\"status\":\"CLOSED\"}", 403);
        patchTicket(owner, id, "{\"priority\":\"URGENT\"}", 403);
        patchTicket(agent, id, "{\"status\":\"IN_PROGRESS\"}", 200);
        patchTicket(owner, id, "{\"title\":\"Trop tard\"}", 403);
    }

    @Test
    void agentModifiePrioriteEtStatutAvecTransitionsValides() throws Exception {
        Account agent = support.account(Role.AGENT);
        long id = create(support.account(Role.REQUESTER));
        patchTicket(agent, id, "{\"status\":\"RESOLVED\"}", 409);
        patchTicket(agent, id, "{\"status\":\"CLOSED\"}", 409);
        patchTicket(agent, id, "{\"status\":\"IN_PROGRESS\",\"priority\":\"HIGH\"}", 200);
        patchTicket(agent, id, "{\"status\":\"OPEN\"}", 409);
        patchTicket(agent, id, "{\"status\":\"RESOLVED\"}", 200);
        patchTicket(agent, id, "{\"status\":\"IN_PROGRESS\"}", 200);
        patchTicket(agent, id, "{\"status\":\"RESOLVED\"}", 200);
        patchTicket(agent, id, "{\"status\":\"CLOSED\"}", 200);
        mvc.perform(get("/api/tickets/" + id).header("Authorization", agent.bearer()))
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void reouvrirUnTicketClosedEstReserveAuxAdmins() throws Exception {
        Account agent = support.account(Role.AGENT);
        Account admin = support.account(Role.ADMIN);
        long id = create(support.account(Role.REQUESTER));
        for (String s : new String[] {"IN_PROGRESS", "RESOLVED", "CLOSED"}) {
            patchTicket(agent, id, "{\"status\":\"" + s + "\"}", 200);
        }
        patchTicket(agent, id, "{\"status\":\"OPEN\"}", 403);
        patchTicket(admin, id, "{\"status\":\"OPEN\"}", 200);
    }

    @Test
    void statutInconnuEn400() throws Exception {
        Account agent = support.account(Role.AGENT);
        long id = create(support.account(Role.REQUESTER));
        patchTicket(agent, id, "{\"status\":\"PAUSED\"}", 400);
    }

    @Test
    void seulUnAdminSupprime() throws Exception {
        Account admin = support.account(Role.ADMIN);
        long id = create(support.account(Role.REQUESTER));
        mvc.perform(delete("/api/tickets/" + id).header("Authorization", support.account(Role.AGENT).bearer()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/tickets/" + id).header("Authorization", admin.bearer()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/tickets/" + id).header("Authorization", admin.bearer()))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/tickets/" + id).header("Authorization", admin.bearer()))
                .andExpect(status().isNotFound());
    }
}
