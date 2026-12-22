package fr.miage.skull.ladderservice.controller;

import fr.miage.skull.ladderservice.service.LadderService;
import fr.miage.skull.ladderservice.service.LadderService.GameView;
import fr.miage.skull.ladderservice.service.LadderService.RankingEntry;
import fr.miage.skull.ladderservice.service.LadderService.StatsView;
import fr.miage.skull.ladderservice.service.ResultService.GameResult;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class LadderController {

    private final LadderService ladder;

    public LadderController(LadderService ladder) {
        this.ladder = ladder;
    }

    private static UUID userId(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }

    @PostMapping("/games/results")
    @ResponseStatus(HttpStatus.CREATED)
    public GameView record(@RequestBody GameResult result) {
        return ladder.record(result);
    }

    @GetMapping("/users/{userId}/history")
    public List<GameView> history(@PathVariable UUID userId) {
        return ladder.history(userId);
    }

    @GetMapping("/users/{userId}/stats")
    public StatsView userStats(@PathVariable UUID userId) {
        return ladder.stats(userId);
    }

    @GetMapping("/ladder")
    public List<RankingEntry> ranking(@RequestParam(defaultValue = "wins") String sort,
                                      @RequestParam(defaultValue = "10") int limit) {
        return ladder.ranking(sort, limit);
    }

    @GetMapping("/me/history")
    public List<GameView> myHistory(@AuthenticationPrincipal Jwt jwt) {
        return ladder.history(userId(jwt));
    }

    @GetMapping("/me/stats")
    public StatsView myStats(@AuthenticationPrincipal Jwt jwt) {
        return ladder.stats(userId(jwt));
    }

    @GetMapping("/games/{gameId}/result")
    public GameView detail(@PathVariable UUID gameId, @AuthenticationPrincipal Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        boolean admin = roles != null && roles.contains("ADMIN");
        return ladder.detail(gameId, jwt.getSubject(), admin);
    }
}