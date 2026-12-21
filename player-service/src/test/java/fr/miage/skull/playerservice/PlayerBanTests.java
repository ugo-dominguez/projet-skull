package fr.miage.skull.playerservice;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class PlayerBanTests {

    @Autowired
    MockMvc mvc;

    private String createPlayer(String email, String username) throws Exception {
        String body = "{\"email\":\"" + email + "\",\"username\":\"" + username + "\",\"password\":\"secret123\"}";
        String resp = mvc.perform(post("/players").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resp, "$.id");
    }

    private String token(String email, String password) throws Exception {
        String resp = mvc.perform(post("/players/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resp, "$.token");
    }

    @Test
    void adminCanBanAndUnban() throws Exception {
        long t = System.currentTimeMillis();
        String victimId = createPlayer("ban-" + t + "@skull.fr", "Victime" + t);
        String admin = token("admin@skull.fr", "admin123");

        mvc.perform(put("/players/" + victimId + "/ban").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.banned").value(true));

        mvc.perform(put("/players/" + victimId + "/unban").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.banned").value(false));
    }

    @Test
    void nonAdminCannotBan() throws Exception {
        long t = System.currentTimeMillis();
        String callerEmail = "notadmin-" + t + "@skull.fr";
        createPlayer(callerEmail, "PasAdmin" + t);
        String victimId = createPlayer("victim2-" + t + "@skull.fr", "Victime2" + t);

        mvc.perform(put("/players/" + victimId + "/ban")
                        .header("Authorization", "Bearer " + token(callerEmail, "secret123")))
                .andExpect(status().isForbidden());
    }

    @Test
    void bannedPlayerCannotLogin() throws Exception {
        long t = System.currentTimeMillis();
        String email = "banned-" + t + "@skull.fr";
        String id = createPlayer(email, "Banni" + t);

        mvc.perform(put("/players/" + id + "/ban")
                        .header("Authorization", "Bearer " + token("admin@skull.fr", "admin123")))
                .andExpect(status().isOk());

        mvc.perform(post("/players/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"secret123\"}"))
                .andExpect(status().isForbidden());
    }
}
