package io.github.hberg1.supportticketing.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.hberg1.supportticketing.IntegrationTest;
import io.github.hberg1.supportticketing.TestSupport;
import io.github.hberg1.supportticketing.TestSupport.Account;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class UserIntegrationTests {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TestSupport support;
    @Autowired
    private UserRepository users;

    private ResultActions changeRole(Account who, Object userId, String json) throws Exception {
        return mvc.perform(put("/api/users/" + userId + "/role").header("Authorization", who.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void adminPromeutUnDemandeurEnAgent() throws Exception {
        Account admin = support.account(Role.ADMIN);
        Account target = support.account(Role.REQUESTER);
        changeRole(admin, target.user().getId(), "{\"role\":\"AGENT\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("AGENT"));
        org.assertj.core.api.Assertions.assertThat(users.findById(target.user().getId()).orElseThrow().getRole())
                .isEqualTo(Role.AGENT);
    }

    @Test
    void agentReceoit403SurLeChangementDeRole() throws Exception {
        Account agent = support.account(Role.AGENT);
        Account target = support.account(Role.REQUESTER);
        changeRole(agent, target.user().getId(), "{\"role\":\"ADMIN\"}").andExpect(status().isForbidden());
        org.assertj.core.api.Assertions.assertThat(users.findById(target.user().getId()).orElseThrow().getRole())
                .isEqualTo(Role.REQUESTER);
    }

    @Test
    void demandeurReceoit403() throws Exception {
        Account requester = support.account(Role.REQUESTER);
        changeRole(requester, requester.user().getId(), "{\"role\":\"ADMIN\"}").andExpect(status().isForbidden());
    }

    @Test
    void sansTokenEn401() throws Exception {
        mvc.perform(put("/api/users/1/role").contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void roleInvalideOuAbsentEn400EtUtilisateurInconnuEn404() throws Exception {
        Account admin = support.account(Role.ADMIN);
        Account target = support.account(Role.REQUESTER);
        changeRole(admin, target.user().getId(), "{\"role\":\"BOSS\"}").andExpect(status().isBadRequest());
        changeRole(admin, target.user().getId(), "{}").andExpect(status().isBadRequest());
        changeRole(admin, 999999999L, "{\"role\":\"AGENT\"}").andExpect(status().isNotFound());
        changeRole(admin, "abc", "{\"role\":\"AGENT\"}").andExpect(status().isBadRequest());
    }

    @Test
    void agentEtAdminListentLesUtilisateursFiltresParRole() throws Exception {
        Account agent = support.account(Role.AGENT);
        mvc.perform(get("/api/users").param("role", "AGENT").header("Authorization", agent.bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.role != 'AGENT')]").isEmpty())
                .andExpect(jsonPath("$[?(@.id == " + agent.user().getId() + ")]").isNotEmpty())
                .andExpect(jsonPath("$[0].password").doesNotExist())
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
        mvc.perform(get("/api/users").header("Authorization", support.account(Role.ADMIN).bearer()))
                .andExpect(status().isOk());
    }

    @Test
    void demandeurNePeutPasListerLesUtilisateurs() throws Exception {
        mvc.perform(get("/api/users").header("Authorization", support.account(Role.REQUESTER).bearer()))
                .andExpect(status().isForbidden());
    }

    @Test
    void unAdminNePeutPasChangerSonPropreRole() throws Exception {
        Account admin = support.account(Role.ADMIN);
        changeRole(admin, admin.user().getId(), "{\"role\":\"AGENT\"}").andExpect(status().isForbidden());
        // Redemander son rôle actuel n'est pas un changement.
        changeRole(admin, admin.user().getId(), "{\"role\":\"ADMIN\"}").andExpect(status().isOk());
    }

    @Test
    void unAdminPeutRetrograderUnAutreAdmin() throws Exception {
        Account admin = support.account(Role.ADMIN);
        Account other = support.account(Role.ADMIN);
        changeRole(admin, other.user().getId(), "{\"role\":\"AGENT\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("AGENT"));
    }
}
