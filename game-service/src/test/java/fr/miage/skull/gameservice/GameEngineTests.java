package fr.miage.skull.gameservice;

import fr.miage.skull.gameservice.model.DiscType;
import fr.miage.skull.gameservice.model.Game;
import fr.miage.skull.gameservice.model.GameStatus;
import fr.miage.skull.gameservice.model.PlayerGame;
import fr.miage.skull.gameservice.model.Round;
import fr.miage.skull.gameservice.model.RoundStatus;
import fr.miage.skull.gameservice.service.GameEngine;
import fr.miage.skull.gameservice.service.IllegalMoveException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class GameEngineTests {

    private GameEngine engine;
    private Game partie;
    private PlayerGame j0;
    private PlayerGame j1;
    private PlayerGame j2;

    @BeforeEach
    void setUp() {
        // vrai moteur, graine fixe : le tirage des places et des disques perdus est toujours le même
        engine = new GameEngine(new Random(42));
        partie = new Game();
        for (String nom : new String[]{"Alice", "Bob", "Chloe"}) {
            PlayerGame p = new PlayerGame();
            p.setUsername(nom);
            partie.getPlayerGames().add(p);
        }
        engine.start(partie);
        j0 = engine.bySeat(partie, 0);
        j1 = engine.bySeat(partie, 1);
        j2 = engine.bySeat(partie, 2);
    }

    private Round manche() {
        return engine.currentRound(partie);
    }

    private void chacunPose(DiscType d0, DiscType d1, DiscType d2) {
        engine.place(partie, j0, d0);
        engine.place(partie, j1, d1);
        engine.place(partie, j2, d2);
    }

    @Test
    void auDebutChaqueJoueurATroisFleursEtUnCrane() {
        for (PlayerGame p : partie.getPlayerGames()) {
            assertEquals(4, engine.hand(p).size());
            assertEquals(1, engine.hand(p).stream().filter(d -> d.getType() == DiscType.SKULL).count());
        }
        assertEquals(GameStatus.IN_PROGRESS, partie.getStatus());
        assertEquals(RoundStatus.PLACING, manche().getStatus());
        assertEquals(j0, engine.currentPlayer(partie));
    }

    @Test
    void onNePeutPasJouerHorsDeSonTour() {
        assertThrows(IllegalMoveException.class, () -> engine.place(partie, j1, DiscType.FLOWER));
    }

    @Test
    void onNePeutPasEncherirAvantQueToutLeMondeAitPose() {
        engine.place(partie, j0, DiscType.FLOWER);

        assertThrows(IllegalMoveException.class, () -> engine.bid(partie, j1, 1));
    }

    @Test
    void uneEnchereNePeutPasDepasserLesDisquesPoses() {
        chacunPose(DiscType.FLOWER, DiscType.FLOWER, DiscType.FLOWER);

        assertThrows(IllegalMoveException.class, () -> engine.bid(partie, j0, 4));
    }

    @Test
    void leChallengerDoitDAbordRetournerSaProprePile() {
        chacunPose(DiscType.FLOWER, DiscType.FLOWER, DiscType.FLOWER);
        engine.bid(partie, j0, 3);

        assertEquals(RoundStatus.CHALLENGE, manche().getStatus());
        assertThrows(IllegalMoveException.class, () -> engine.reveal(partie, j0, j1.getSeat()));
    }

    @Test
    void quandToutLeMondeSeRetireLeDernierEncherisseurReleveLeDefi() {
        chacunPose(DiscType.FLOWER, DiscType.FLOWER, DiscType.FLOWER);
        engine.bid(partie, j0, 1);
        engine.fold(partie, j1);
        engine.fold(partie, j2);

        assertEquals(RoundStatus.CHALLENGE, manche().getStatus());
        assertEquals(j0.getSeat(), manche().getChallengerSeat());
        assertEquals(1, manche().getTargetBid());
    }

    @Test
    void unDefiReussiRapporteUnPointEtLanceUneNouvelleManche() {
        chacunPose(DiscType.FLOWER, DiscType.FLOWER, DiscType.FLOWER);
        engine.bid(partie, j0, 3);
        engine.reveal(partie, j0, null);
        engine.reveal(partie, j0, j1.getSeat());
        engine.reveal(partie, j0, j2.getSeat());

        assertEquals(1, j0.getScore());
        assertEquals(2, manche().getRoundNumber());
        assertEquals(RoundStatus.PLACING, manche().getStatus());
        assertEquals(4, engine.hand(j0).size());
    }

    @Test
    void tomberSurUnCraneFaitPerdreUnDisque() {
        chacunPose(DiscType.FLOWER, DiscType.SKULL, DiscType.FLOWER);
        engine.bid(partie, j0, 3);
        engine.reveal(partie, j0, null);
        engine.reveal(partie, j0, j1.getSeat());

        assertEquals(3, j0.getRemainingDiscs());
        assertEquals(0, j0.getScore());
        assertEquals(3, engine.hand(j0).size());
        assertEquals(2, manche().getRoundNumber());
    }

    @Test
    void deuxPointsFontGagnerLaPartie() {
        j0.setScore(1);
        chacunPose(DiscType.FLOWER, DiscType.FLOWER, DiscType.FLOWER);
        engine.bid(partie, j0, 3);
        engine.reveal(partie, j0, null);
        engine.reveal(partie, j0, j1.getSeat());
        engine.reveal(partie, j0, j2.getSeat());

        assertEquals(GameStatus.FINISHED, partie.getStatus());
        assertEquals(j0.getSeat(), partie.getWinnerSeat());
    }
}
