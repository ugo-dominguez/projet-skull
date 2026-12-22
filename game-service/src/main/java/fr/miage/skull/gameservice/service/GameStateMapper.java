package fr.miage.skull.gameservice.service;

import fr.miage.skull.gameservice.model.*;
import fr.miage.skull.gameservice.service.GameStateView.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

@Component
public class GameStateMapper {

    private final GameEngine engine;
    private final Duration timeout;

    public GameStateMapper(GameEngine engine, @Value("${game.turn-timeout-minutes:3}") long minutes) {
        this.engine = engine;
        this.timeout = Duration.ofMinutes(minutes);
    }

    public GameStateView toView(Game g, PlayerGame me) {
        Round r = engine.currentRound(g);
        boolean running = g.getStatus() == GameStatus.IN_PROGRESS && r != null;

        String phase = switch (g.getStatus()) {
            case WAITING -> "WAITING";
            case FINISHED -> "FINISHED";
            case IN_PROGRESS -> r == null ? "WAITING" : r.getStatus().name();
        };

        boolean myTurn = running && me != null && !me.isHasLeft() && !me.isEliminated()
                && me.getSeat() == r.getCurrentSeat();

        Integer currentBid = null;
        String currentBidder = null;
        if (running && !r.getBids().isEmpty()) {
            Bid last = r.getBids().get(r.getBids().size() - 1);
            currentBid = last.getValue();
            currentBidder = last.getPlayerGame().getUsername();
        }

        List<PlayerState> players = g.getPlayerGames().stream()
                .sorted(Comparator.comparingInt(PlayerGame::getSeat))
                .map(this::playerState).toList();

        return new GameStateView(
                g.getId(), g.getStatus(), phase, r == null ? 0 : r.getRoundNumber(),
                me == null ? null : me.getSeat(),
                running ? r.getCurrentSeat() : null,
                running ? engine.bySeat(g, r.getCurrentSeat()).getUsername() : null,
                myTurn,
                currentBid, currentBidder,
                running ? r.getTargetBid() : null,
                running ? r.getChallengerSeat() : null,
                running ? r.getRevealedFlowers() : 0,
                engine.discsOnTable(g), g.getWinnerSeat(), g.getLastEvent(), turnSecondsLeft(g, running),
                players, myState(me), actions(g, r, me, myTurn));
    }

    private PlayerState playerState(PlayerGame p) {
        List<String> revealed = p.getDiscs().stream()
                .filter(d -> d.getStatus() == DiscStatus.REVEALED)
                .sorted(Comparator.comparingInt((Disc d) -> d.getPilePosition()).reversed())
                .map(d -> d.getType().name()).toList();
        return new PlayerState(p.getSeat(), p.isAi() ? null : p.getUserId(), p.getUsername(), p.getSkinId(),
                p.controlledByAi(), p.isHasLeft(), p.isEliminated(), p.isFolded(),
                p.getScore(), p.getRemainingDiscs(),
                engine.placedCount(p), engine.hiddenPile(p).size(), revealed);
    }

    private MyState myState(PlayerGame me) {
        if (me == null) return null;
        List<Disc> hand = engine.hand(me);
        int flowers = (int) hand.stream().filter(d -> d.getType() == DiscType.FLOWER).count();
        int skulls = hand.size() - flowers;
        List<PileDisc> pile = me.getDiscs().stream()
                .filter(d -> d.getPilePosition() != null
                        && (d.getStatus() == DiscStatus.ON_PILE || d.getStatus() == DiscStatus.REVEALED))
                .sorted(Comparator.comparingInt(Disc::getPilePosition))
                .map(d -> new PileDisc(d.getType().name(), d.getStatus() == DiscStatus.REVEALED))
                .toList();
        return new MyState(flowers, skulls, pile);
    }

    private Actions actions(Game g, Round r, PlayerGame me, boolean myTurn) {
        if (!myTurn) return Actions.none();
        int total = engine.discsOnTable(g);

        if (r.getStatus() == RoundStatus.PLACING) {
            List<Disc> hand = engine.hand(me);
            boolean flower = hand.stream().anyMatch(d -> d.getType() == DiscType.FLOWER);
            boolean skull = hand.stream().anyMatch(d -> d.getType() == DiscType.SKULL);
            boolean canBid = total >= 1 && engine.lapComplete(g);
            return new Actions(flower, skull, canBid, 1, total, false, false, false, List.of());
        }
        if (r.getStatus() == RoundStatus.BIDDING) {
            int min = engine.currentBid(r) + 1;
            return new Actions(false, false, min <= total, min, total, true, false, false, List.of());
        }
        if (r.getStatus() == RoundStatus.CHALLENGE) {
            boolean ownFirst = !engine.hiddenPile(me).isEmpty();
            List<Integer> targets = ownFirst ? List.of()
                    : g.getPlayerGames().stream()
                    .filter(x -> x != me && !engine.hiddenPile(x).isEmpty())
                    .map(PlayerGame::getSeat).toList();
            return new Actions(false, false, false, 0, 0, false, true, ownFirst, targets);
        }
        return Actions.none();
    }

    private Long turnSecondsLeft(Game g, boolean running) {
        if (!running || g.getLastActionAt() == null) return null;
        long s = Duration.between(Instant.now(), g.getLastActionAt().plus(timeout)).toSeconds();
        return Math.max(0, s);
    }
}