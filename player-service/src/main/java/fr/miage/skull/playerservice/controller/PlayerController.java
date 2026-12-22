package fr.miage.skull.playerservice.controller;

import fr.miage.skull.playerservice.service.PlayerService;
import fr.miage.skull.playerservice.service.PlayerService.CreatePlayer;
import fr.miage.skull.playerservice.service.PlayerService.LoginRequest;
import fr.miage.skull.playerservice.service.PlayerService.LoginResponse;
import fr.miage.skull.playerservice.service.PlayerService.PlayerView;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/players")
public class PlayerController {

    private final PlayerService players;

    public PlayerController(PlayerService players) {
        this.players = players;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerView create(@RequestBody CreatePlayer req) {
        return players.create(req);
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest req) {
        return players.login(req);
    }

    @GetMapping("/me")
    public PlayerView me(@AuthenticationPrincipal Jwt jwt) {
        return players.get(UUID.fromString(jwt.getSubject()));
    }

    @GetMapping
    public List<PlayerView> list() {
        return players.list();
    }

    @PutMapping("/{id}/ban")
    public PlayerView ban(@PathVariable UUID id) {
        return players.ban(id);
    }

    @PutMapping("/{id}/unban")
    public PlayerView unban(@PathVariable UUID id) {
        return players.unban(id);
    }
}