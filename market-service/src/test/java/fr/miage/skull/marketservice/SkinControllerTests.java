package fr.miage.skull.marketservice;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SkinControllerTests {

    @Autowired
    MockMvc mvc;

    // Simule un utilisateur authentifié par JWT (identifiant + rôles), sans passer par le player-service
    private static RequestPostProcessor user(String id, String... roles) {
        return jwt().jwt(j -> j.subject(id).claim("username", "user-" + id.substring(0, 8)).claim("roles", List.of(roles)))
                .authorities(Arrays.stream(roles).map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toArray(SimpleGrantedAuthority[]::new));
    }

    private static RequestPostProcessor player() {
        return user(UUID.randomUUID().toString(), "PLAYER");
    }

    private static RequestPostProcessor admin() {
        return user(UUID.randomUUID().toString(), "PLAYER", "ADMIN");
    }

    private String createLockedSkin() throws Exception {
        String name = "Test-" + UUID.randomUUID().toString().substring(0, 8);
        String resp = mvc.perform(post("/skins").with(admin()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"description\":\"Skin de test\","
                                + "\"flowerImage\":\"f.png\",\"skullImage\":\"s.png\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unlocked").value(false))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resp, "$.id");
    }

    private static int solve(String question) {
        String[] parts = question.trim().split("\\s+");
        int a = Integer.parseInt(parts[0]);
        int b = Integer.parseInt(parts[2]);
        return switch (parts[1]) {
            case "+" -> a + b;
            case "-" -> a - b;
            default -> a * b;
        };
    }

    @Test
    void listerLesSkinsNecessiteDEtreConnecte() throws Exception {
        mvc.perform(get("/skins")).andExpect(status().isUnauthorized());
    }

    @Test
    void lesSkinsDeDepartSontDisponibles() throws Exception {
        mvc.perform(get("/skins").with(player()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Classique')].unlocked").value(true))
                .andExpect(jsonPath("$[?(@.name == 'Japon')].unlocked").value(false));
    }

    @Test
    void unJoueurNePeutPasCreerDeSkin() throws Exception {
        mvc.perform(post("/skins").with(player()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Interdit\",\"flowerImage\":\"f.png\",\"skullImage\":\"s.png\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unAdminPeutCreerUnSkinVerrouille() throws Exception {
        createLockedSkin();
    }

    @Test
    void unAchatAvecUneMauvaiseReponseEstRefuse() throws Exception {
        String skinId = createLockedSkin();
        RequestPostProcessor me = player();

        String challenge = mvc.perform(post("/skins/" + skinId + "/challenge").with(me))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String challengeId = JsonPath.read(challenge, "$.challengeId");

        mvc.perform(post("/skins/" + skinId + "/purchase").with(me).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + challengeId + "\",\"answer\":-1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unAchatAvecLaBonneReponseDebloqueLeSkin() throws Exception {
        String skinId = createLockedSkin();
        RequestPostProcessor me = player();

        String challenge = mvc.perform(post("/skins/" + skinId + "/challenge").with(me))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String challengeId = JsonPath.read(challenge, "$.challengeId");
        int answer = solve(JsonPath.read(challenge, "$.question"));

        mvc.perform(post("/skins/" + skinId + "/purchase").with(me).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + challengeId + "\",\"answer\":" + answer + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unlocked").value(true));

        mvc.perform(get("/me/skins").with(me))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.skinId == '" + skinId + "')]").isNotEmpty());
    }

    @Test
    void lesRoutesInternesSontReserveesAuxServices() throws Exception {
        mvc.perform(get("/internal/users/" + UUID.randomUUID() + "/skins/" + UUID.randomUUID()).with(player()))
                .andExpect(status().isForbidden());
    }
}
