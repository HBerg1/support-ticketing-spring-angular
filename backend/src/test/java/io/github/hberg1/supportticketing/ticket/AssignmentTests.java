package io.github.hberg1.supportticketing.ticket;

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
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class AssignmentTests {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TestSupport support;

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

    private ResultActions assign(Account who, long ticketId, String assigneeId) throws Exception {
        return mvc.perform(put("/api/tickets/" + ticketId + "/assignee").header("Authorization", who.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"assigneeId\":" + assigneeId + "}"));
    }

    @Test
    void assignerUnAgentPasseUnTicketOpenEnInProgress() throws Exception {
        Account agent = support.account(Role.AGENT);
        long id = createTicket(support.account(Role.REQUESTER));
        assign(agent, id, String.valueOf(agent.user().getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.assignee.id").value(agent.user().getId()));
    }

    @Test
    void assignerUnAdminEstPossibleEtUnAgentPeutAssignerUnAutre() throws Exception {
        Account agent = support.account(Role.AGENT);
        Account admin = support.account(Role.ADMIN);
        long id = createTicket(support.account(Role.REQUESTER));
        assign(agent, id, String.valueOf(admin.user().getId()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.assignee.id").value(admin.user().getId()));
    }

    @Test
    void assignerUnDemandeurEn409() throws Exception {
        Account agent = support.account(Role.AGENT);
        Account requester = support.account(Role.REQUESTER);
        long id = createTicket(requester);
        assign(agent, id, String.valueOf(requester.user().getId())).andExpect(status().isConflict());
        mvc.perform(get("/api/tickets/" + id).header("Authorization", agent.bearer()))
                .andExpect(jsonPath("$.status").value("OPEN")).andExpect(jsonPath("$.assignee").doesNotExist());
    }

    @Test
    void assigneeInexistantEn404EtTicketInexistantEn404() throws Exception {
        Account agent = support.account(Role.AGENT);
        long id = createTicket(support.account(Role.REQUESTER));
        assign(agent, id, "999999999").andExpect(status().isNotFound());
        assign(agent, 999999999L, String.valueOf(agent.user().getId())).andExpect(status().isNotFound());
    }

    @Test
    void demandeurNePeutPasAssignerEn403() throws Exception {
        Account requester = support.account(Role.REQUESTER);
        Account agent = support.account(Role.AGENT);
        long id = createTicket(requester);
        assign(requester, id, String.valueOf(agent.user().getId())).andExpect(status().isForbidden());
    }

    @Test
    void desassignerUnTicketEnCoursLeRemetOuvert() throws Exception {
        Account agent = support.account(Role.AGENT);
        long id = createTicket(support.account(Role.REQUESTER));
        assign(agent, id, String.valueOf(agent.user().getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        assign(agent, id, "null").andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee").doesNotExist())
                .andExpect(jsonPath("$.status").value("OPEN"));
    }

    @Test
    void desassignerUnTicketResoluNeChangePasSonStatut() throws Exception {
        Account agent = support.account(Role.AGENT);
        long id = createTicket(support.account(Role.REQUESTER));
        assign(agent, id, String.valueOf(agent.user().getId())).andExpect(status().isOk());
        mvc.perform(patch("/api/tickets/" + id).header("Authorization", agent.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"RESOLVED\"}"))
                .andExpect(status().isOk());
        assign(agent, id, "null").andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee").doesNotExist())
                .andExpect(jsonPath("$.status").value("RESOLVED"));
    }

    @Test
    void filtrerLaListeParAssigne() throws Exception {
        Account agent = support.account(Role.AGENT);
        long id = createTicket(support.account(Role.REQUESTER));
        createTicket(support.account(Role.REQUESTER));
        assign(agent, id, String.valueOf(agent.user().getId())).andExpect(status().isOk());
        mvc.perform(get("/api/tickets").param("assigneeId", String.valueOf(agent.user().getId()))
                .header("Authorization", agent.bearer()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id));
    }

    @Test
    void assignerSansLeChampAssigneeIdEstRefuse() throws Exception {
        Account agent = support.account(Role.AGENT);
        long id = createTicket(support.account(Role.REQUESTER));
        mvc.perform(put("/api/tickets/" + id + "/assignee").header("Authorization", agent.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }
}
