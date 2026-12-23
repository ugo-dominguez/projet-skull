package fr.miage.skull.ladderservice;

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
class LadderControllerTests {

    @Autowired
    MockMvc mvc;

    // Simule un utilisateur authentifié par JWT (identifiant + rôles), sans passer par le player-service
    private static RequestPostProcessor user(String id, String... roles) {
        return jwt().jwt(j -> j.subject(id).claim("roles", List.of(roles)))
                .authorities(Arrays.stream(roles).map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toArray(SimpleGrantedAuthority[]::new));
    }

    private static RequestPostProcessor service() {
        return user("game-service", "SERVICE");
    }

    // Résultat d'une partie : le gagnant, le perdant et une IA
    private static String result(String gameId, String winnerId, String loserId) {
        return "{\"gameId\":\"" + gameId + "\",\"players\":["
                + "{\"userId\":\"" + winnerId + "\",\"displayName\":\"Gagnant\",\"ai\":false,\"score\":2,"
                + "\"remainingDiscs\":4,\"winner\":true,\"hasLeft\":false},"
                + "{\"userId\":\"" + loserId + "\",\"displayName\":\"Perdant\",\"ai\":false,\"score\":0,"
                + "\"remainingDiscs\":3,\"winner\":false,\"hasLeft\":false},"
                + "{\"userId\":null,\"displayName\":\"IA-1\",\"ai\":true,\"score\":1,"
                + "\"remainingDiscs\":2,\"winner\":false,\"hasLeft\":false}]}";
    }

    @Test
    void unJoueurNePeutPasEnregistrerUnResultat() throws Exception {
        String me = UUID.randomUUID().toString();
        mvc.perform(post("/games/results").with(user(me, "PLAYER")).contentType(MediaType.APPLICATION_JSON)
                        .content(result(UUID.randomUUID().toString(), me, UUID.randomUUID().toString())))
                .andExpect(status().isForbidden());
    }

    @Test
    void leResultatDUnePartieMetAJourLesStatistiques() throws Exception {
        String winner = UUID.randomUUID().toString();
        String loser = UUID.randomUUID().toString();
        String gameId = UUID.randomUUID().toString();

        mvc.perform(post("/games/results").with(service()).contentType(MediaType.APPLICATION_JSON)
                        .content(result(gameId, winner, loser)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.players.length()").value(3));

        mvc.perform(get("/me/stats").with(user(winner, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gamesPlayed").value(1))
                .andExpect(jsonPath("$.wins").value(1))
                .andExpect(jsonPath("$.ratio").value(1.0));

        mvc.perform(get("/me/stats").with(user(loser, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gamesPlayed").value(1))
                .andExpect(jsonPath("$.wins").value(0));
    }

    @Test
    void unePartieNePeutPasEtreEnregistreeDeuxFois() throws Exception {
        String gameId = UUID.randomUUID().toString();
        String body = result(gameId, UUID.randomUUID().toString(), UUID.randomUUID().toString());

        mvc.perform(post("/games/results").with(service()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/games/results").with(service()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void lHistoriqueContientLaPartieJouee() throws Exception {
        String winner = UUID.randomUUID().toString();
        String gameId = UUID.randomUUID().toString();
        mvc.perform(post("/games/results").with(service()).contentType(MediaType.APPLICATION_JSON)
                        .content(result(gameId, winner, UUID.randomUUID().toString())))
                .andExpect(status().isCreated());

        mvc.perform(get("/me/history").with(user(winner, "PLAYER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].gameId").value(gameId));
    }

    @Test
    void leDetailDUnePartieEstReserveAuxParticipants() throws Exception {
        String winner = UUID.randomUUID().toString();
        String gameId = UUID.randomUUID().toString();
        mvc.perform(post("/games/results").with(service()).contentType(MediaType.APPLICATION_JSON)
                        .content(result(gameId, winner, UUID.randomUUID().toString())))
                .andExpect(status().isCreated());

        mvc.perform(get("/games/" + gameId + "/result").with(user(winner, "PLAYER")))
                .andExpect(status().isOk());
        mvc.perform(get("/games/" + gameId + "/result").with(user(UUID.randomUUID().toString(), "PLAYER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void leClassementFonctionneParVictoiresEtParRatio() throws Exception {
        String me = UUID.randomUUID().toString();
        mvc.perform(get("/ladder").param("sort", "wins").with(user(me, "PLAYER")))
                .andExpect(status().isOk());
        mvc.perform(get("/ladder").param("sort", "ratio").with(user(me, "PLAYER")))
                .andExpect(status().isOk());
        mvc.perform(get("/ladder").param("sort", "nimporte").with(user(me, "PLAYER")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void lHistoriqueDUnAutreJoueurEstReserveALAdmin() throws Exception {
        mvc.perform(get("/users/" + UUID.randomUUID() + "/history").with(user(UUID.randomUUID().toString(), "PLAYER")))
                .andExpect(status().isForbidden());
    }
}
