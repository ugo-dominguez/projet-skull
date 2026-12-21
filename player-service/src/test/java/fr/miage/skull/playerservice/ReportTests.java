package fr.miage.skull.playerservice;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ReportTests {

    private static final String PASSWORD = "secret123";

    @Autowired
    MockMvc mvc;

    record Account(String id, String email, String token) {}

    private Account newPlayer(String name) throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = name.toLowerCase() + "-" + suffix + "@skull.fr";
        String created = mvc.perform(post("/players").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"username\":\"" + name + "-" + suffix
                                + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Account(JsonPath.read(created, "$.id"), email, login(email, PASSWORD));
    }

    private String login(String email, String password) throws Exception {
        String resp = mvc.perform(post("/players/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resp, "$.token");
    }

    private String adminToken() throws Exception {
        return login("admin@skull.fr", "admin123");
    }

    private String report(Account reporter, Account reported, String reason) throws Exception {
        String resp = mvc.perform(post("/reports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + reporter.token())
                        .content("{\"reportedId\":\"" + reported.id() + "\",\"reason\":\"" + reason + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resp, "$.id");
    }

    // ---------- Création d'un signalement ----------

    @Test
    void unJoueurPeutSignalerUnAutreJoueur() throws Exception {
        Account alice = newPlayer("Alice");
        Account bob = newPlayer("Bob");

        mvc.perform(post("/reports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + alice.token())
                        .content("{\"reportedId\":\"" + bob.id() + "\",\"reason\":\"Suspicion de triche\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reporterId").value(alice.id()))
                .andExpect(jsonPath("$.reportedId").value(bob.id()))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void signalerSansEtreConnecteEstRefuse() throws Exception {
        Account bob = newPlayer("Bob");

        mvc.perform(post("/reports").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reportedId\":\"" + bob.id() + "\",\"reason\":\"Triche\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unJoueurNePeutPasSeSignalerLuiMeme() throws Exception {
        Account alice = newPlayer("Alice");

        mvc.perform(post("/reports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + alice.token())
                        .content("{\"reportedId\":\"" + alice.id() + "\",\"reason\":\"Test\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unSignalementSansRaisonEstRefuse() throws Exception {
        Account alice = newPlayer("Alice");
        Account bob = newPlayer("Bob");

        mvc.perform(post("/reports").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + alice.token())
                        .content("{\"reportedId\":\"" + bob.id() + "\",\"reason\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    // ---------- Droits d'accès ----------

    @Test
    void unJoueurNePeutPasVoirLaListeDesSignalements() throws Exception {
        Account alice = newPlayer("Alice");

        mvc.perform(get("/reports").header("Authorization", "Bearer " + alice.token()))
                .andExpect(status().isForbidden());
    }

    @Test
    void unJoueurNePeutPasTraiterUnSignalement() throws Exception {
        Account alice = newPlayer("Alice");
        Account bob = newPlayer("Bob");
        String reportId = report(alice, bob, "Triche");

        mvc.perform(put("/reports/" + reportId + "/ban").header("Authorization", "Bearer " + alice.token()))
                .andExpect(status().isForbidden());
        mvc.perform(put("/reports/" + reportId + "/dismiss").header("Authorization", "Bearer " + alice.token()))
                .andExpect(status().isForbidden());
    }

    // ---------- Traitement par l'administrateur ----------

    @Test
    void lAdminVoitLeSignalementEnAttente() throws Exception {
        Account alice = newPlayer("Alice");
        Account bob = newPlayer("Bob");
        String reportId = report(alice, bob, "Triche");

        mvc.perform(get("/reports").header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + reportId + "')].status").value("PENDING"));
    }

    @Test
    void lAdminBannitLeJoueurSignale() throws Exception {
        Account alice = newPlayer("Alice");
        Account bob = newPlayer("Bob");
        String reportId = report(alice, bob, "Triche");

        mvc.perform(put("/reports/" + reportId + "/ban").header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REVIEWED"));

        // Bob est banni : il ne peut plus se connecter
        mvc.perform(post("/players/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + bob.email() + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isForbidden());

        // Le signalement n'est plus dans la liste des signalements en attente
        mvc.perform(get("/reports").header("Authorization", "Bearer " + adminToken()))
                .andExpect(jsonPath("$[?(@.id == '" + reportId + "')]").isEmpty());
    }

    @Test
    void lAdminClasseLeSignalementSansSuite() throws Exception {
        Account alice = newPlayer("Alice");
        Account bob = newPlayer("Bob");
        String reportId = report(alice, bob, "Propos insultants");

        mvc.perform(put("/reports/" + reportId + "/dismiss").header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISMISSED"));

        // Bob n'est pas banni : il peut toujours se connecter
        login(bob.email(), PASSWORD);

        mvc.perform(get("/reports").header("Authorization", "Bearer " + adminToken()))
                .andExpect(jsonPath("$[?(@.id == '" + reportId + "')]").isEmpty());
    }

    @Test
    void unSignalementDejaTraiteNePeutPasEtreRetraite() throws Exception {
        Account alice = newPlayer("Alice");
        Account bob = newPlayer("Bob");
        String reportId = report(alice, bob, "Triche");
        String admin = adminToken();

        mvc.perform(put("/reports/" + reportId + "/dismiss").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
        mvc.perform(put("/reports/" + reportId + "/ban").header("Authorization", "Bearer " + admin))
                .andExpect(status().isConflict());
    }

    @Test
    void traiterUnSignalementInconnuRenvoie404() throws Exception {
        mvc.perform(put("/reports/" + UUID.randomUUID() + "/ban").header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isNotFound());
    }
}
