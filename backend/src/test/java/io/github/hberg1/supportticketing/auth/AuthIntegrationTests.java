package io.github.hberg1.supportticketing.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.hberg1.supportticketing.IntegrationTest;
import io.github.hberg1.supportticketing.user.Role;
import io.github.hberg1.supportticketing.user.UserRepository;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@IntegrationTest
class AuthIntegrationTests {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private UserRepository users;
    @Autowired
    private org.springframework.security.oauth2.jwt.JwtEncoder encoder;

    private static String registerBody(String email, String password) {
        return """
                {"email":"%s","password":"%s","displayName":"Alice"}""".formatted(email, password);
    }

    private static String loginBody(String email, String password) {
        return """
                {"email":"%s","password":"%s"}""".formatted(email, password);
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody(email, "motdepasse1"))).andExpect(status().isCreated());
    }

    private String token(String email, String password) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(loginBody(email, password))).andExpect(status().isOk()).andReturn();
        String body = r.getResponse().getContentAsString();
        int i = body.indexOf("\"accessToken\":\"") + 15;
        return body.substring(i, body.indexOf('"', i));
    }

    @Test
    void inscriptionCreeUnDemandeurSansExposerLeMotDePasse() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("Alice1@Example.com", "motdepasse1")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("alice1@example.com"))
                .andExpect(jsonPath("$.role").value("REQUESTER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        assertThat(users.findByEmail("alice1@example.com").orElseThrow().getPasswordHash())
                .startsWith("$2").doesNotContain("motdepasse1");
    }

    @Test
    void inscriptionEmailDejaPrisEn409() throws Exception {
        register("alice2@example.com");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("ALICE2@example.com", "motdepasse1")))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void inscriptionInvalideEn400() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("pas-un-email", "court")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void loginReussiRenvoieUnJwt() throws Exception {
        register("alice3@example.com");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(loginBody("alice3@example.com", "motdepasse1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andExpect(jsonPath("$.user.email").value("alice3@example.com"));
    }

    @Test
    void loginMauvaisMotDePasseEn401() throws Exception {
        register("alice4@example.com");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(loginBody("alice4@example.com", "mauvais-mot-de-passe")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void loginEmailInconnuEn401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(loginBody("inconnu@example.com", "motdepasse1")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void meAvecTokenValide() throws Exception {
        register("alice5@example.com");
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token("alice5@example.com", "motdepasse1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice5@example.com"));
    }

    @Test
    void meSansTokenEn401() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void tokenInvalideEn401() throws Exception {
        mvc.perform(get("/api/me").header("Authorization", "Bearer n-importe-quoi"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void tokenExpireEn401() throws Exception {
        Instant past = Instant.now().minusSeconds(7200);
        JwtClaimsSet claims = JwtClaimsSet.builder().subject("1").issuedAt(past)
                .expiresAt(past.plusSeconds(60)).claim("role", "ADMIN").build();
        String expired = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                claims)).getTokenValue();
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenSigneAvecUneAutreCleEn401() throws Exception {
        var otherKey = new SecretKeySpec("une-autre-cle-de-32-caracteres-ou-plus!!".getBytes(StandardCharsets.UTF_8),
                "HmacSHA256");
        var other = new NimbusJwtEncoder(new ImmutableSecret<>(otherKey));
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().subject("1").issuedAt(now)
                .expiresAt(now.plusSeconds(600)).claim("role", "ADMIN").build();
        String forged = other.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                claims)).getTokenValue();
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminInitialCree() throws Exception {
        assertThat(users.findByEmail("admin@test.local").orElseThrow().getRole()).isEqualTo(Role.ADMIN);
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(loginBody("admin@test.local", "admin-password-test")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ADMIN"));
    }
}
