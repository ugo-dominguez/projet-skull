package fr.miage.skull.gameservice;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class GameControllerTests {

    @Autowired
    MockMvc mvc;

    // Simule un joueur authentifié par JWT, sans passer par le player-service
    private static RequestPostProcessor player(String id) {
        return jwt().jwt(j -> j.subject(id).claim("username", "J-" + id.substring(0, 6)).claim("roles", List.of("PLAYER")))
                .authorities(new SimpleGrantedAuthority("ROLE_PLAYER"));
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }

    private String createGame(String userId, int maxPlayers, int aiCount) throws Exception {
        String resp = mvc.perform(post("/games").with(player(userId)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxPlayers\":" + maxPlayers + ",\"aiCount\":" + aiCount + ",\"skinId\":null}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resp, "$.id");
    }

    @Test
    void creerUnePartieNecessiteDEtreConnecte() throws Exception {
        mvc.perform(post("/games").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxPlayers\":3,\"aiCount\":1,\"skinId\":null}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void leNombreDeJoueursDoitEtreEntre3Et6() throws Exception {
        mvc.perform(post("/games").with(player(newId())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxPlayers\":2,\"aiCount\":1,\"skinId\":null}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/games").with(player(newId())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxPlayers\":7,\"aiCount\":1,\"skinId\":null}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unePartieAvecUnePlaceHumaineLibreEstOuverte() throws Exception {
        String creator = newId();
        String gameId = createGame(creator, 4, 2);

        mvc.perform(get("/games/" + gameId).with(player(creator)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.humanSlots").value(2))
                .andExpect(jsonPath("$.humansJoined").value(1));

        mvc.perform(get("/games").with(player(newId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + gameId + "')]").isNotEmpty());
    }

    @Test
    void laPartieDemarreQuandElleEstComplete() throws Exception {
        String gameId = createGame(newId(), 3, 1);

        mvc.perform(post("/games/" + gameId + "/join").with(player(newId())).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.players.length()").value(3));
    }

    @Test
    void onNePeutPasRejoindreDeuxFoisLaMemePartie() throws Exception {
        String creator = newId();
        String gameId = createGame(creator, 4, 1);

        mvc.perform(post("/games/" + gameId + "/join").with(player(creator)).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict());
    }

    @Test
    void siLeDernierHumainQuitteUnePartieEnAttenteElleEstSupprimee() throws Exception {
        String creator = newId();
        String gameId = createGame(creator, 4, 1);

        mvc.perform(post("/games/" + gameId + "/leave").with(player(creator)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/games/" + gameId).with(player(creator)))
                .andExpect(status().isNotFound());
    }

    @Test
    void unNonParticipantNePeutPasVoirLEtatDeLaPartie() throws Exception {
        String gameId = createGame(newId(), 3, 2);

        mvc.perform(get("/games/" + gameId + "/state").with(player(newId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void contreDesIALeJoueurPeutPoserUnDisque() throws Exception {
        String me = newId();
        // 3 joueurs dont 2 IA : la partie démarre tout de suite et les IA jouent jusqu'au tour du joueur
        String gameId = createGame(me, 3, 2);

        mvc.perform(get("/games/" + gameId + "/state").with(player(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.myTurn").value(true))
                .andExpect(jsonPath("$.actions.canPlaceFlower").value(true))
                .andExpect(jsonPath("$.me.handFlowers").value(3));

        mvc.perform(post("/games/" + gameId + "/place").with(player(me)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"FLOWER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(gameId));
    }

    @Test
    void encherirAvantQueToutLeMondeAitPoseEstRefuse() throws Exception {
        String me = newId();
        String gameId = createGame(me, 3, 2);

        mvc.perform(post("/games/" + gameId + "/bid").with(player(me)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":1}"))
                .andExpect(status().isConflict());
    }
}
