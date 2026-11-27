package io.github.hberg1.supportticketing.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.hberg1.supportticketing.IntegrationTest;
import io.github.hberg1.supportticketing.TestSupport;
import io.github.hberg1.supportticketing.user.Role;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.yaml.snakeyaml.Yaml;

/**
 * Vérifie que l'OpenAPI généré par le code (springdoc) reste cohérent avec le contrat figé docs/openapi.yaml :
 * mêmes routes et méthodes, mêmes paramètres, mêmes statuts de succès, mêmes champs et énumérations des schémas.
 * Les réponses d'erreur (ProblemDetail) sont vérifiées par les tests d'intégration, pas ici.
 */
@IntegrationTest
class OpenApiContractTests {

    private static final Set<String> METHODS = Set.of("get", "post", "put", "patch", "delete");
    private static final Path CONTRACT = Path.of("..", "docs", "openapi.yaml");

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TestSupport support;

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) {
        return o == null ? Map.of() : (Map<String, Object>) o;
    }

    private Map<String, Object> contract() throws IOException {
        return map(new Yaml().load(Files.readString(CONTRACT)));
    }

    private Map<String, Object> generated() throws Exception {
        String json = mvc.perform(get("/v3/api-docs").header("Authorization", support.account(Role.REQUESTER).bearer()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return map(new Yaml().load(json));
    }

    private static Set<String> operations(Map<String, Object> doc) {
        Set<String> ops = new TreeSet<>();
        map(doc.get("paths")).forEach((path, item) -> map(item).keySet().stream().filter(METHODS::contains)
                .forEach(m -> ops.add(m.toUpperCase() + " " + path)));
        return ops;
    }

    @SuppressWarnings("unchecked")
    private static Set<String> parameters(Map<String, Object> doc, Map<String, Object> pathItem,
            Map<String, Object> operation) {
        Set<String> names = new TreeSet<>();
        for (Object source : new Object[] {pathItem.get("parameters"), operation.get("parameters")}) {
            if (source == null) {
                continue;
            }
            for (Object p : (List<Object>) source) {
                Map<String, Object> param = map(p);
                if (param.containsKey("$ref")) {
                    String ref = (String) param.get("$ref");
                    param = map(map(map(doc.get("components")).get("parameters"))
                            .get(ref.substring(ref.lastIndexOf('/') + 1)));
                }
                names.add(param.get("in") + ":" + param.get("name"));
            }
        }
        return names;
    }

    private static Set<String> successCodes(Map<String, Object> operation) {
        Set<String> codes = new TreeSet<>();
        map(operation.get("responses")).keySet().stream().filter(c -> c.startsWith("2")).forEach(codes::add);
        return codes;
    }

    @SuppressWarnings("unchecked")
    private static Set<Object> enumerations(Object node) {
        Set<Object> found = new java.util.HashSet<>();
        if (node instanceof Map<?, ?> m) {
            m.forEach((k, v) -> {
                if ("enum".equals(k)) {
                    found.add(v);
                } else {
                    found.addAll(enumerations(v));
                }
            });
        } else if (node instanceof List<?> l) {
            l.forEach(v -> found.addAll(enumerations(v)));
        }
        return found;
    }

    @Test
    void memesRoutesEtMethodes() throws Exception {
        assertThat(operations(generated())).isEqualTo(operations(contract()));
    }

    @Test
    void memesParametresEtStatutsDeSucces() throws Exception {
        Map<String, Object> c = contract();
        Map<String, Object> g = generated();
        for (String op : operations(c)) {
            String[] parts = op.split(" ", 2);
            String method = parts[0].toLowerCase();
            Map<String, Object> cItem = map(map(c.get("paths")).get(parts[1]));
            Map<String, Object> gItem = map(map(g.get("paths")).get(parts[1]));
            Map<String, Object> cOp = map(cItem.get(method));
            Map<String, Object> gOp = map(gItem.get(method));
            assertThat(parameters(g, gItem, gOp)).as("paramètres de " + op).isEqualTo(parameters(c, cItem, cOp));
            assertThat(successCodes(gOp)).as("statuts de succès de " + op).isEqualTo(successCodes(cOp));
        }
    }

    @Test
    void memesChampsEtEnumerationsDesSchemas() throws Exception {
        Map<String, Object> cSchemas = map(map(contract().get("components")).get("schemas"));
        Map<String, Object> gSchemas = map(map(generated().get("components")).get("schemas"));
        Set<String> compared = new TreeSet<>(cSchemas.keySet());
        compared.remove("ProblemDetail");
        for (String name : compared) {
            Map<String, Object> cs = map(cSchemas.get(name));
            Map<String, Object> gs = map(gSchemas.get(name));
            if (cs.containsKey("enum")) {
                // springdoc insère les énumérations dans les propriétés au lieu d'en faire des schémas nommés
                assertThat(enumerations(gSchemas)).as("énumération " + name).contains(cs.get("enum"));
                continue;
            }
            assertThat(gs).as("schéma " + name + " présent dans l'API générée").isNotEmpty();
            assertThat(map(gs.get("properties")).keySet()).as("champs de " + name)
                    .isEqualTo(map(cs.get("properties")).keySet());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void champsObligatoiresDesRequetes() throws Exception {
        Map<String, Object> cSchemas = map(map(contract().get("components")).get("schemas"));
        Map<String, Object> gSchemas = map(map(generated().get("components")).get("schemas"));
        for (String name : List.of("RegisterRequest", "LoginRequest", "TicketCreate", "CommentCreate", "RoleUpdate")) {
            Set<Object> expected = new TreeSet<>((List<Object>) map(cSchemas.get(name)).get("required"));
            Set<Object> actual = new TreeSet<>((List<Object>) map(gSchemas.get(name)).get("required"));
            assertThat(actual).as("champs obligatoires de " + name).isEqualTo(expected);
        }
    }

    @Test
    void laDescriptionDeLApiExigeUneAuthentification() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v3/api-docs.yaml")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v3/api-docs").header("Authorization", "Bearer jeton.invalide.ici"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/v3/api-docs.yaml").header("Authorization", support.account(Role.AGENT).bearer()))
                .andExpect(status().isOk());
    }
}
