package fr.miage.skull.gameservice.controller;

import fr.miage.skull.gameservice.model.DiscType;
import fr.miage.skull.gameservice.service.GameStateView;
import fr.miage.skull.gameservice.service.GameplayService;
import fr.miage.skull.gameservice.service.LobbyService;
import fr.miage.skull.gameservice.service.LobbyService.GameView;
import fr.miage.skull.gameservice.service.MarketClient;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/games")
public class GameController {

    record CreateGame(int maxPlayers, int aiCount, UUID skinId) {}
    record JoinGame(UUID skinId) {}
    record PlaceRequest(DiscType type) {}
    record BidRequest(int value) {}
    record RevealRequest(Integer targetSeat) {}

    private final LobbyService lobby;
    private final GameplayService gameplay;
    private final MarketClient market;

    public GameController(LobbyService lobby, GameplayService gameplay, MarketClient market) {
        this.lobby = lobby;
        this.gameplay = gameplay;
        this.market = market;
    }

    private static UUID userId(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }
    private static String username(Jwt jwt) { return jwt.getClaimAsString("username"); }

    private void checkSkin(UUID userId, UUID skinId) {
        if (skinId != null && !market.owns(userId, skinId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vous ne possédez pas cette apparence");
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GameView create(@AuthenticationPrincipal Jwt jwt, @RequestBody CreateGame req) {
        checkSkin(userId(jwt), req.skinId());
        return lobby.create(userId(jwt), username(jwt), req.maxPlayers(), req.aiCount(), req.skinId());
    }

    @GetMapping
    public List<GameView> listOpen() {
        return lobby.listOpen();
    }

    @GetMapping("/mine")
    public List<GameView> mine(@AuthenticationPrincipal Jwt jwt) {
        return lobby.listMine(userId(jwt));
    }

    @GetMapping("/{id}")
    public GameView get(@PathVariable UUID id) {
        return lobby.get(id);
    }

    @PostMapping("/{id}/join")
    public GameView join(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                         @RequestBody(required = false) JoinGame req) {
        UUID skinId = req == null ? null : req.skinId();
        checkSkin(userId(jwt), skinId);
        return lobby.join(id, userId(jwt), username(jwt), skinId);
    }

    @PostMapping("/{id}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        lobby.leave(id, userId(jwt));
    }

    @GetMapping("/{id}/state")
    public GameStateView state(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return gameplay.state(id, userId(jwt));
    }

    @PostMapping("/{id}/place")
    public GameStateView place(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                               @RequestBody PlaceRequest req) {
        return gameplay.place(id, userId(jwt), req.type());
    }

    @PostMapping("/{id}/bid")
    public GameStateView bid(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                             @RequestBody BidRequest req) {
        return gameplay.bid(id, userId(jwt), req.value());
    }

    @PostMapping("/{id}/fold")
    public GameStateView fold(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return gameplay.fold(id, userId(jwt));
    }

    @PostMapping("/{id}/reveal")
    public GameStateView reveal(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt,
                                @RequestBody(required = false) RevealRequest req) {
        return gameplay.reveal(id, userId(jwt), req == null ? null : req.targetSeat());
    }
}