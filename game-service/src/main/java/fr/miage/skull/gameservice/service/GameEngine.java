package fr.miage.skull.gameservice.service;

import fr.miage.skull.gameservice.model.*;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

@Component
public class GameEngine {

    public static final int WINNING_SCORE = 2;

    private final Random random;

    public GameEngine(Random random) {
        this.random = random;
    }

    public void start(Game game) {
        game.setLastActionAt(Instant.now());
        game.setStatus(GameStatus.IN_PROGRESS);

        List<PlayerGame> order = new ArrayList<>(game.getPlayerGames());
        Collections.shuffle(order, random);
        for (int i = 0; i < order.size(); i++) {
            order.get(i).setSeat(i);
        }

        for (PlayerGame pg : game.getPlayerGames()) {
            for (int i = 0; i < 3; i++) addDisc(pg, DiscType.FLOWER);
            addDisc(pg, DiscType.SKULL);
        }

        Round first = new Round();
        first.setGame(game);
        first.setRoundNumber(1);
        first.setStatus(RoundStatus.PLACING);
        first.setCurrentSeat(0);
        game.getRounds().add(first);
    }

    private void addDisc(PlayerGame pg, DiscType type) {
        Disc d = new Disc();
        d.setPlayerGame(pg);
        d.setType(type);
        d.setStatus(DiscStatus.IN_HAND);
        pg.getDiscs().add(d);
    }

    public void abandon(Game g) {
        Round r = currentRound(g);
        if (r != null) r.setStatus(RoundStatus.FINISHED);
        g.setStatus(GameStatus.FINISHED);
        g.setWinnerSeat(null);
        g.setFinishedAt(Instant.now());
        g.setLastEvent("Partie abandonnée : tous les joueurs humains ont quitté la table.");
    }

    public Round currentRound(Game g) {
        List<Round> rounds = g.getRounds();
        return rounds.isEmpty() ? null : rounds.get(rounds.size() - 1);
    }

    public PlayerGame bySeat(Game g, int seat) {
        return g.getPlayerGames().stream().filter(p -> p.getSeat() == seat).findFirst()
                .orElseThrow(() -> new IllegalStateException("Siège inconnu : " + seat));
    }

    public PlayerGame currentPlayer(Game g) {
        Round r = currentRound(g);
        return r == null ? null : bySeat(g, r.getCurrentSeat());
    }

    public List<Disc> hand(PlayerGame p) {
        return p.getDiscs().stream().filter(d -> d.getStatus() == DiscStatus.IN_HAND).toList();
    }

    public List<Disc> hiddenPile(PlayerGame p) {
        return p.getDiscs().stream()
                .filter(d -> d.getStatus() == DiscStatus.ON_PILE)
                .sorted(Comparator.comparingInt((Disc d) -> d.getPilePosition()).reversed())
                .toList();
    }

    public int placedCount(PlayerGame p) {
        return (int) p.getDiscs().stream()
                .filter(d -> d.getStatus() == DiscStatus.ON_PILE || d.getStatus() == DiscStatus.REVEALED)
                .count();
    }

    public int discsOnTable(Game g) {
        return g.getPlayerGames().stream().mapToInt(this::placedCount).sum();
    }

    public boolean lapComplete(Game g) {
        return g.getPlayerGames().stream().filter(p -> !p.isEliminated()).allMatch(p -> placedCount(p) >= 1);
    }

    public int currentBid(Round r) {
        return r.getBids().isEmpty() ? 0 : r.getBids().get(r.getBids().size() - 1).getValue();
    }

    public boolean pileHasSkull(PlayerGame p) {
        return p.getDiscs().stream()
                .anyMatch(d -> d.getStatus() == DiscStatus.ON_PILE && d.getType() == DiscType.SKULL);
    }

    public void place(Game g, PlayerGame p, DiscType type) {
        Round r = requireTurn(g, p);
        if (r.getStatus() != RoundStatus.PLACING) {
            throw illegal("On ne peut plus poser de disque : les enchères ont commencé");
        }
        if (type == null) throw illegal("Type de disque requis");
        Disc d = hand(p).stream().filter(x -> x.getType() == type).findFirst()
                .orElseThrow(() -> illegal("Vous n'avez plus de "
                        + (type == DiscType.FLOWER ? "fleur" : "crâne") + " en main"));
        int position = placedCount(p);
        d.setStatus(DiscStatus.ON_PILE);
        d.setPilePosition(position);
        r.setCurrentSeat(nextSeat(g, p.getSeat(), x -> !x.isEliminated()));
    }

    public void bid(Game g, PlayerGame p, int value) {
        Round r = requireTurn(g, p);
        if (r.getStatus() == RoundStatus.PLACING) {
            if (!lapComplete(g)) throw illegal("Tous les joueurs doivent d'abord poser un disque");
        } else if (r.getStatus() != RoundStatus.BIDDING) {
            throw illegal("Les enchères sont closes");
        }

        int total = discsOnTable(g);
        int min = currentBid(r) + 1;
        if (value < min) throw illegal("L'enchère doit être d'au moins " + min);
        if (value > total) {
            throw illegal("L'enchère ne peut pas dépasser le nombre de disques posés (" + total + ")");
        }

        Bid b = new Bid();
        b.setRound(r);
        b.setPlayerGame(p);
        b.setValue(value);
        b.setBidOrder(r.getBids().size() + 1);
        r.getBids().add(b);

        if (value == total) {
            startChallenge(r, p);
            return;
        }
        r.setStatus(RoundStatus.BIDDING);
        r.setCurrentSeat(nextSeat(g, p.getSeat(), x -> !x.isEliminated() && !x.isFolded()));
    }

    public void fold(Game g, PlayerGame p) {
        Round r = requireTurn(g, p);
        if (r.getStatus() != RoundStatus.BIDDING) {
            throw illegal("On ne peut se retirer que pendant les enchères");
        }
        p.setFolded(true);
        List<PlayerGame> remaining = g.getPlayerGames().stream()
                .filter(x -> !x.isEliminated() && !x.isFolded()).toList();
        if (remaining.size() == 1) {
            startChallenge(r, remaining.get(0));
        } else {
            r.setCurrentSeat(nextSeat(g, p.getSeat(), x -> !x.isEliminated() && !x.isFolded()));
        }
    }

    public void reveal(Game g, PlayerGame p, Integer targetSeat) {
        Round r = requireTurn(g, p);
        if (r.getStatus() != RoundStatus.CHALLENGE) throw illegal("Aucun défi en cours");

        PlayerGame target;
        if (!hiddenPile(p).isEmpty()) {
            if (targetSeat != null && targetSeat != p.getSeat()) {
                throw illegal("Vous devez d'abord retourner toute votre propre pile");
            }
            target = p;
        } else {
            if (targetSeat == null) throw illegal("Choisissez la pile d'un adversaire");
            target = g.getPlayerGames().stream().filter(x -> x.getSeat() == targetSeat).findFirst()
                    .orElseThrow(() -> illegal("Siège inconnu"));
            if (target == p) throw illegal("Votre pile est déjà retournée");
            if (hiddenPile(target).isEmpty()) throw illegal("Cette pile n'a plus de disque caché");
        }

        Disc top = hiddenPile(target).get(0);
        top.setStatus(DiscStatus.REVEALED);

        if (top.getType() == DiscType.SKULL) {
            failChallenge(g, r, p, target);
        } else {
            r.setRevealedFlowers(r.getRevealedFlowers() + 1);
            if (r.getRevealedFlowers() >= r.getTargetBid()) {
                succeedChallenge(g, r, p);
            }
        }
    }

    private void startChallenge(Round r, PlayerGame challenger) {
        r.setStatus(RoundStatus.CHALLENGE);
        r.setChallengerSeat(challenger.getSeat());
        r.setTargetBid(currentBid(r));
        r.setRevealedFlowers(0);
        r.setCurrentSeat(challenger.getSeat());
    }

    private void succeedChallenge(Game g, Round r, PlayerGame p) {
        p.setScore(p.getScore() + 1);
        String event = p.getUsername() + " réussit son défi de " + r.getTargetBid()
                + " fleur(s) et marque 1 point.";
        if (p.getScore() >= WINNING_SCORE) {
            g.setLastEvent(event + " " + p.getUsername() + " remporte la partie !");
            finish(g, r, p.getSeat());
        } else {
            g.setLastEvent(event);
            nextRound(g, r, p.getSeat());
        }
    }

    private void failChallenge(Game g, Round r, PlayerGame p, PlayerGame skullOwner) {
        List<Disc> candidates = p.getDiscs().stream()
                .filter(d -> d.getStatus() != DiscStatus.LOST).toList();
        Disc lost = candidates.get(random.nextInt(candidates.size()));
        lost.setStatus(DiscStatus.LOST);
        lost.setPilePosition(null);
        p.setRemainingDiscs(p.getRemainingDiscs() - 1);

        String owner = skullOwner == p ? "son propre crâne" : "le crâne de " + skullOwner.getUsername();
        String event = p.getUsername() + " tombe sur " + owner + " lors de son défi de "
                + r.getTargetBid() + " et perd un disque.";

        if (p.getRemainingDiscs() <= 0) {
            p.setEliminated(true);
            event += " " + p.getUsername() + " est éliminé.";
        }

        List<PlayerGame> alive = g.getPlayerGames().stream().filter(x -> !x.isEliminated()).toList();
        if (alive.size() == 1) {
            g.setLastEvent(event + " " + alive.get(0).getUsername() + " est le dernier en jeu et gagne !");
            finish(g, r, alive.get(0).getSeat());
        } else {
            g.setLastEvent(event);
            nextRound(g, r, p.getSeat());
        }
    }

    private void nextRound(Game g, Round old, int startCandidate) {
        old.setStatus(RoundStatus.FINISHED);
        for (PlayerGame pg : g.getPlayerGames()) {
            pg.setFolded(false);
            for (Disc d : pg.getDiscs()) {
                if (d.getStatus() != DiscStatus.LOST) {
                    d.setStatus(DiscStatus.IN_HAND);
                    d.setPilePosition(null);
                }
            }
        }
        int start = bySeat(g, startCandidate).isEliminated()
                ? nextSeat(g, startCandidate, x -> !x.isEliminated())
                : startCandidate;

        Round next = new Round();
        next.setGame(g);
        next.setRoundNumber(old.getRoundNumber() + 1);
        next.setStatus(RoundStatus.PLACING);
        next.setCurrentSeat(start);
        g.getRounds().add(next);
    }

    private void finish(Game g, Round r, int winnerSeat) {
        r.setStatus(RoundStatus.FINISHED);
        g.setStatus(GameStatus.FINISHED);
        g.setWinnerSeat(winnerSeat);
        g.setFinishedAt(Instant.now());
    }

    private Round requireTurn(Game g, PlayerGame p) {
        if (g.getStatus() != GameStatus.IN_PROGRESS) throw illegal("La partie n'est pas en cours");
        if (p.isHasLeft()) throw illegal("Vous avez quitté la partie");
        if (p.isEliminated()) throw illegal("Vous êtes éliminé");
        Round r = currentRound(g);
        if (r == null || r.getCurrentSeat() != p.getSeat()) throw illegal("Ce n'est pas votre tour");
        return r;
    }

    private int nextSeat(Game g, int from, Predicate<PlayerGame> eligible) {
        int n = g.getPlayerGames().size();
        for (int i = 1; i <= n; i++) {
            PlayerGame candidate = bySeat(g, (from + i) % n);
            if (eligible.test(candidate)) return candidate.getSeat();
        }
        throw new IllegalStateException("Aucun joueur éligible pour le prochain tour");
    }

    private static IllegalMoveException illegal(String message) {
        return new IllegalMoveException(message);
    }
}