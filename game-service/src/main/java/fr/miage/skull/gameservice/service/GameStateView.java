package fr.miage.skull.gameservice.service;

import fr.miage.skull.gameservice.model.GameStatus;

import java.util.List;
import java.util.UUID;

public record GameStateView(
        UUID id, GameStatus status, String phase, int roundNumber,
        Integer mySeat, Integer currentSeat, String currentPlayer, boolean myTurn,
        Integer currentBid, String currentBidder, Integer targetBid, Integer challengerSeat,
        int revealedFlowers, int discsOnTable, Integer winnerSeat, String lastEvent, Long turnSecondsLeft,
        List<PlayerState> players, MyState me, Actions actions) {

    public record PlayerState(int seat, UUID userId, String username, UUID skinId, boolean ai, boolean left,
                              boolean eliminated, boolean folded, int score, int remainingDiscs,
                              int pileSize, int hidden, List<String> revealed) {}

    public record PileDisc(String type, boolean revealed) {}

    public record MyState(int handFlowers, int handSkulls, List<PileDisc> pile) {}

    public record Actions(boolean canPlaceFlower, boolean canPlaceSkull, boolean canBid,
                          int minBid, int maxBid, boolean canFold, boolean canReveal,
                          boolean mustRevealOwnFirst, List<Integer> revealTargets) {
        public static Actions none() {
            return new Actions(false, false, false, 0, 0, false, false, false, List.of());
        }
    }
}