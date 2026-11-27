package io.github.hberg1.supportticketing.ticket;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.hberg1.supportticketing.IntegrationTest;
import io.github.hberg1.supportticketing.TestSupport;
import io.github.hberg1.supportticketing.TestSupport.Account;
import io.github.hberg1.supportticketing.user.Role;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class TicketListTests {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TestSupport support;

    private long create(Account owner, String title, String priority) throws Exception {
        String body = mvc.perform(post("/api/tickets").header("Authorization", owner.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"%s\",\"description\":\"d\",\"priority\":\"%s\"}".formatted(title, priority)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int i = body.indexOf("\"id\":") + 5;
        int j = i;
        while (Character.isDigit(body.charAt(j))) {
            j++;
        }
        return Long.parseLong(body.substring(i, j));
    }

    private void setStatus(Account staff, long id, String s) throws Exception {
        mvc.perform(patch("/api/tickets/" + id).header("Authorization", staff.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + s + "\"}"))
                .andExpect(status().isOk());
    }

    private ResultActions list(Account who, String query) throws Exception {
        var request = get("/api/tickets").header("Authorization", who.bearer());
        if (!query.isEmpty()) {
            for (String pair : query.split("&")) {
                String[] kv = pair.split("=", 2);
                request.param(kv[0], kv[1]);
            }
        }
        return mvc.perform(request);
    }

    @Test
    void demandeurNeVoitQueSesTickets() throws Exception {
        Account a = support.account(Role.REQUESTER);
        Account b = support.account(Role.REQUESTER);
        create(a, "A1", "LOW");
        create(a, "A2", "LOW");
        create(b, "B1", "LOW");
        list(a, "").andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2));
        list(b, "").andExpect(jsonPath("$.totalElements").value(1));
        // un demandeur ne peut pas contourner la restriction par le filtre
        list(b, "assigneeId=" + a.user().getId()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void filtresCombines() throws Exception {
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Account owner = support.account(Role.REQUESTER);
        Account agent = support.account(Role.AGENT);
        long t1 = create(owner, tag + " reseau", "HIGH");
        create(owner, tag + " imprimante", "HIGH");
        create(owner, tag + " clavier", "LOW");
        setStatus(agent, t1, "IN_PROGRESS");
        list(agent, "q=" + tag).andExpect(jsonPath("$.totalElements").value(3));
        list(agent, "q=" + tag + "&priority=HIGH").andExpect(jsonPath("$.totalElements").value(2));
        list(agent, "q=" + tag + "&priority=HIGH&status=IN_PROGRESS")
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(t1));
        list(agent, "q=" + tag.toUpperCase() + " RESEAU").andExpect(jsonPath("$.totalElements").value(1));
        list(agent, "q=" + tag + "&status=CLOSED").andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void caracteresSpeciauxDansQSontLitteraux() throws Exception {
        Account owner = support.account(Role.REQUESTER);
        create(owner, "100% fiable", "LOW");
        create(owner, "1000 fiable", "LOW");
        list(owner, "q=100%").andExpect(jsonPath("$.totalElements").value(1));
        list(owner, "q=_").andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void paginationEtTaillesDePage() throws Exception {
        Account owner = support.account(Role.REQUESTER);
        for (int i = 0; i < 5; i++) {
            create(owner, "P" + i, "LOW");
        }
        list(owner, "size=2&page=0").andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(5)).andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.size").value(2)).andExpect(jsonPath("$.page").value(0));
        list(owner, "size=2&page=2").andExpect(jsonPath("$.content.length()").value(1));
        list(owner, "size=2&page=9").andExpect(jsonPath("$.content.length()").value(0));
        list(owner, "").andExpect(jsonPath("$.size").value(20));
    }

    @Test
    void tailleEtPageInvalidesEn400() throws Exception {
        Account owner = support.account(Role.REQUESTER);
        list(owner, "size=0").andExpect(status().isBadRequest());
        list(owner, "size=101").andExpect(status().isBadRequest());
        list(owner, "page=-1").andExpect(status().isBadRequest());
        list(owner, "status=NOPE").andExpect(status().isBadRequest());
        list(owner, "q=" + "x".repeat(101)).andExpect(status().isBadRequest());
    }

    @Test
    void tri() throws Exception {
        Account owner = support.account(Role.REQUESTER);
        create(owner, "B titre", "LOW");
        create(owner, "A titre", "LOW");
        create(owner, "C titre", "LOW");
        list(owner, "sort=title,asc").andExpect(jsonPath("$.content[0].title").value("A titre"))
                .andExpect(jsonPath("$.content[2].title").value("C titre"));
        list(owner, "sort=title,desc").andExpect(jsonPath("$.content[0].title").value("C titre"));
        list(owner, "").andExpect(jsonPath("$.content[0].title").value("C titre"));
        list(owner, "sort=passwordHash,asc").andExpect(status().isBadRequest());
        list(owner, "sort=title,sideways").andExpect(status().isBadRequest());
    }

    @Test
    void triParPrioriteSuitLaGraviteEtNonLOrdreAlphabetique() throws Exception {
        Account agent = support.account(Role.AGENT);
        Account owner = support.account(Role.REQUESTER);
        String tag = UUID.randomUUID().toString().substring(0, 8);
        create(owner, tag + "-m", "MEDIUM");
        create(owner, tag + "-u", "URGENT");
        create(owner, tag + "-l", "LOW");
        create(owner, tag + "-h", "HIGH");
        list(agent, "q=" + tag + "&sort=priority,desc").andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].priority").value(contains("URGENT", "HIGH", "MEDIUM", "LOW")));
        list(agent, "q=" + tag + "&sort=priority,asc")
                .andExpect(jsonPath("$.content[*].priority").value(contains("LOW", "MEDIUM", "HIGH", "URGENT")));
    }

    @Test
    void triParStatutSuitLAvancementEtNonLOrdreAlphabetique() throws Exception {
        Account agent = support.account(Role.AGENT);
        Account owner = support.account(Role.REQUESTER);
        String tag = UUID.randomUUID().toString().substring(0, 8);
        create(owner, tag + "-open", "LOW");
        long progress = create(owner, tag + "-progress", "LOW");
        long resolved = create(owner, tag + "-resolved", "LOW");
        long closed = create(owner, tag + "-closed", "LOW");
        setStatus(agent, progress, "IN_PROGRESS");
        for (long id : new long[] {resolved, closed}) {
            setStatus(agent, id, "IN_PROGRESS");
            setStatus(agent, id, "RESOLVED");
        }
        setStatus(agent, closed, "CLOSED");
        list(agent, "q=" + tag + "&sort=status,asc").andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].status")
                        .value(contains("OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED")));
    }

    @Test
    void rechercheParTitreIgnoreLesAccentsEtLaCasse() throws Exception {
        Account agent = support.account(Role.AGENT);
        Account owner = support.account(Role.REQUESTER);
        String tag = UUID.randomUUID().toString().substring(0, 8);
        create(owner, tag + " Écran cassé", "LOW");
        create(owner, tag + " ecran fissuré", "LOW");
        create(owner, tag + " Réseau lent", "LOW");
        for (String q : new String[] {"ecran", "écran", "ÉCRAN", "Ecran"}) {
            list(agent, "q=" + tag + " " + q).andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(2));
        }
        for (String q : new String[] {"reseau", "réseau", "RÉSEAU"}) {
            list(agent, "q=" + tag + " " + q).andExpect(jsonPath("$.totalElements").value(1));
        }
        // Les caractères spéciaux du LIKE restent échappés.
        list(agent, "q=" + tag + " %").andExpect(jsonPath("$.totalElements").value(0));
    }
}
