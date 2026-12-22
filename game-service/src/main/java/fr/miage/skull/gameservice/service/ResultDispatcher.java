package fr.miage.skull.gameservice.service;

import fr.miage.skull.gameservice.model.Game;
import fr.miage.skull.gameservice.model.GameStatus;
import fr.miage.skull.gameservice.repository.GameRepository;
import fr.miage.skull.gameservice.service.LadderClient.GameResult;
import fr.miage.skull.gameservice.service.LadderClient.PlayerResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

@Component
public class ResultDispatcher {

    private static final Logger log = LoggerFactory.getLogger(ResultDispatcher.class);

    private final GameRepository games;
    private final LadderClient ladder;
    private final TransactionTemplate tx;

    public ResultDispatcher(GameRepository games, LadderClient ladder, PlatformTransactionManager tm) {
        this.games = games;
        this.ladder = ladder;
        this.tx = new TransactionTemplate(tm);
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onFinished(GameFinishedEvent event) {
        dispatch(event.gameId());
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 30_000)
    public void retryPending() {
        for (UUID id : games.findUnsentResultIds(GameStatus.FINISHED)) {
            dispatch(id);
        }
    }

    public void dispatch(UUID gameId) {
        try {
            GameResult result = tx.execute(s -> games.findById(gameId)
                    .filter(g -> g.getStatus() == GameStatus.FINISHED && !g.isResultSent())
                    .map(this::build).orElse(null));
            if (result == null) return;

            ladder.sendResult(result);
            tx.executeWithoutResult(s -> games.findById(gameId).ifPresent(g -> g.setResultSent(true)));
            log.info("Résultat de la partie {} transmis au LadderService", gameId);
        } catch (Exception e) {
            log.warn("Envoi du résultat de {} impossible, nouvel essai plus tard : {}", gameId, e.getMessage());
        }
    }

    private GameResult build(Game g) {
        List<PlayerResult> players = g.getPlayerGames().stream().map(pg -> new PlayerResult(
                pg.isAi() ? null : pg.getUserId(),
                pg.getUsername(),
                pg.isAi(),
                pg.getScore(),
                pg.getRemainingDiscs(),
                g.getWinnerSeat() != null && g.getWinnerSeat() == pg.getSeat() && !pg.isHasLeft(),
                pg.isHasLeft())).toList();
        return new GameResult(g.getId(), g.getFinishedAt(), players);
    }
}