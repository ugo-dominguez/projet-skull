package fr.miage.skull.gameservice.service;

import fr.miage.skull.gameservice.model.DiscType;
import fr.miage.skull.gameservice.model.Game;
import fr.miage.skull.gameservice.model.GameStatus;
import fr.miage.skull.gameservice.model.PlayerGame;
import fr.miage.skull.gameservice.repository.GameRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;
import java.util.function.BiConsumer;

@Service
public class GameplayService {

    private static final Logger log = LoggerFactory.getLogger(GameplayService.class);
    static final int MAX_MISSED_TURNS = 2;

    private final GameRepository games;
    private final GameEngine engine;
    private final AiPlayer ai;
    private final GameStateMapper mapper;
    private final ApplicationEventPublisher events;

    public GameplayService(GameRepository games, GameEngine engine, AiPlayer ai,
                           GameStateMapper mapper, ApplicationEventPublisher events) {
        this.games = games;
        this.engine = engine;
        this.ai = ai;
        this.mapper = mapper;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public GameStateView state(UUID gameId, UUID userId) {
        Game g = games.findById(gameId).orElseThrow(GameplayService::notFound);
        PlayerGame me = g.getPlayerGames().stream()
                .filter(p -> userId.equals(p.getUserId())).findFirst()
                .orElseThrow(GameplayService::notMember);
        return mapper.toView(g, me);
    }

    @Transactional
    public GameStateView place(UUID gameId, UUID userId, DiscType type) {
        return act(gameId, userId, (g, p) -> engine.place(g, p, type));
    }

    @Transactional
    public GameStateView bid(UUID gameId, UUID userId, int value) {
        return act(gameId, userId, (g, p) -> engine.bid(g, p, value));
    }

    @Transactional
    public GameStateView fold(UUID gameId, UUID userId) {
        return act(gameId, userId, engine::fold);
    }

    @Transactional
    public GameStateView reveal(UUID gameId, UUID userId, Integer targetSeat) {
        return act(gameId, userId, (g, p) -> engine.reveal(g, p, targetSeat));
    }

    private GameStateView act(UUID gameId, UUID userId, BiConsumer<Game, PlayerGame> action) {
        Game g = games.findByIdForUpdate(gameId).orElseThrow(GameplayService::notFound);
        PlayerGame me = g.getPlayerGames().stream()
                .filter(p -> userId.equals(p.getUserId()) && !p.isHasLeft())
                .findFirst().orElseThrow(GameplayService::notMember);

        boolean wasFinished = g.getStatus() == GameStatus.FINISHED;
        me.setMissedTurns(0);
        action.accept(g, me);
        ai.play(g);
        g.setLastActionAt(Instant.now());
        if (!wasFinished && g.getStatus() == GameStatus.FINISHED) {
            events.publishEvent(new GameFinishedEvent(g.getId()));
        }
        return mapper.toView(g, me);
    }

    @Transactional
    public void skipIdleTurn(UUID gameId, Instant cutoff) {
        Game g = games.findByIdForUpdate(gameId).orElse(null);
        if (g == null || g.getStatus() != GameStatus.IN_PROGRESS) return;
        if (g.getLastActionAt() == null || !g.getLastActionAt().isBefore(cutoff)) return;

        PlayerGame p = engine.currentPlayer(g);
        if (p != null && !p.controlledByAi()) {
            p.setMissedTurns(p.getMissedTurns() + 1);
            log.info("Partie {} : délai dépassé pour {} ({}/{}), l'IA joue son tour",
                    gameId, p.getUsername(), p.getMissedTurns(), MAX_MISSED_TURNS);
            ai.forceMove(g, p);
            if (g.getStatus() == GameStatus.IN_PROGRESS && p.getMissedTurns() >= MAX_MISSED_TURNS) {
                p.setHasLeft(true);
            }
        }
        if (g.getStatus() == GameStatus.IN_PROGRESS) {
            if (g.activeHumanCount() == 0) engine.abandon(g);
            else ai.play(g);
        }
        g.setLastActionAt(Instant.now());
        if (g.getStatus() == GameStatus.FINISHED) {
            events.publishEvent(new GameFinishedEvent(g.getId()));
        }
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Partie inconnue");
    }

    private static ResponseStatusException notMember() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Vous ne participez pas à cette partie");
    }
}