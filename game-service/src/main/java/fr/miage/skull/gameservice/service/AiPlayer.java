package fr.miage.skull.gameservice.service;

import fr.miage.skull.gameservice.model.*;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Random;

@Component
public class AiPlayer {

    private static final int MAX_STEPS = 5000;
    private static final int PLACE_CHANCE = 80;
    private static final int RAISE_NO_SKULL = 70;
    private static final int RAISE_WITH_SKULL = 20;

    private final GameEngine engine;
    private final Random random;

    public AiPlayer(GameEngine engine, Random random) {
        this.engine = engine;
        this.random = random;
    }

    public void play(Game g) {
        for (int i = 0; i < MAX_STEPS && g.getStatus() == GameStatus.IN_PROGRESS; i++) {
            PlayerGame p = engine.currentPlayer(g);
            if (p == null || !p.controlledByAi()) return;
            step(g, p);
        }
    }

    private void step(Game g, PlayerGame p) {
        Round r = engine.currentRound(g);
        switch (r.getStatus()) {
            case PLACING -> stepPlacing(g, p);
            case BIDDING -> stepBidding(g, r, p);
            case CHALLENGE -> stepChallenge(g, p);
            case FINISHED -> throw new IllegalStateException("Manche terminée mais partie en cours");
        }
    }

    private void stepPlacing(Game g, PlayerGame p) {
        List<Disc> hand = engine.hand(p);
        boolean canBid = engine.lapComplete(g);
        boolean bid = hand.isEmpty() || (canBid && random.nextInt(100) >= PLACE_CHANCE);
        if (bid) {
            engine.bid(g, p, Math.max(1, engine.placedCount(p)));
        } else {
            Disc d = hand.get(random.nextInt(hand.size()));
            engine.place(g, p, d.getType());
        }
    }

    private void stepBidding(Game g, Round r, PlayerGame p) {
        int next = engine.currentBid(r) + 1;
        int chance = engine.pileHasSkull(p) ? RAISE_WITH_SKULL : RAISE_NO_SKULL;
        if (next <= engine.discsOnTable(g) && random.nextInt(100) < chance) {
            engine.bid(g, p, next);
        } else {
            engine.fold(g, p);
        }
    }

    private void stepChallenge(Game g, PlayerGame p) {
        if (!engine.hiddenPile(p).isEmpty()) {
            engine.reveal(g, p, null);
            return;
        }
        List<PlayerGame> targets = g.getPlayerGames().stream()
                .filter(x -> x != p && !engine.hiddenPile(x).isEmpty()).toList();
        engine.reveal(g, p, targets.get(random.nextInt(targets.size())).getSeat());
    }

    public void forceMove(Game g, PlayerGame p) {
        step(g, p);
    }
}