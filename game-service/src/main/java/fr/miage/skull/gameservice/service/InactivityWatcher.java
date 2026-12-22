package fr.miage.skull.gameservice.service;

import fr.miage.skull.gameservice.model.GameStatus;
import fr.miage.skull.gameservice.repository.GameRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Component
public class InactivityWatcher {

    private static final Logger log = LoggerFactory.getLogger(InactivityWatcher.class);

    private final GameRepository games;
    private final GameplayService gameplay;
    private final Duration timeout;

    public InactivityWatcher(GameRepository games, GameplayService gameplay,
                             @Value("${game.turn-timeout-minutes:3}") long minutes) {
        this.games = games;
        this.gameplay = gameplay;
        this.timeout = Duration.ofMinutes(minutes);
    }

    @Scheduled(fixedDelay = 15_000, initialDelay = 30_000)
    public void check() {
        Instant cutoff = Instant.now().minus(timeout);
        for (UUID id : games.findIdleIds(GameStatus.IN_PROGRESS, cutoff)) {
            try {
                gameplay.skipIdleTurn(id, cutoff);
            } catch (Exception e) {
                log.warn("Inactivité : traitement de la partie {} impossible : {}", id, e.getMessage());
            }
        }
    }
}