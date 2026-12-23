package fr.miage.skull.gameservice;

import fr.miage.skull.gameservice.model.Disc;
import fr.miage.skull.gameservice.model.DiscType;
import fr.miage.skull.gameservice.model.Game;
import fr.miage.skull.gameservice.model.GameStatus;
import fr.miage.skull.gameservice.model.PlayerGame;
import fr.miage.skull.gameservice.model.Round;
import fr.miage.skull.gameservice.model.RoundStatus;
import fr.miage.skull.gameservice.service.AiPlayer;
import fr.miage.skull.gameservice.service.GameEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Random;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiPlayerTests {

    // faux moteur de jeu et faux hasard : on choisit ce que "tire" l'IA
    @Mock GameEngine engine;
    @Mock Random random;

    private AiPlayer ia;
    private Game partie;
    private PlayerGame robot;
    private PlayerGame adversaire;

    @BeforeEach
    void setUp() {
        ia = new AiPlayer(engine, random);
        partie = new Game();
        partie.setStatus(GameStatus.IN_PROGRESS);
        robot = siege(1, true);
        adversaire = siege(2, false);
        partie.setPlayerGames(List.of(robot, adversaire));
    }

    private PlayerGame siege(int numero, boolean ai) {
        PlayerGame p = new PlayerGame();
        p.setSeat(numero);
        p.setAi(ai);
        return p;
    }

    private Disc disque(DiscType type) {
        Disc d = new Disc();
        d.setType(type);
        return d;
    }

    private void phase(RoundStatus statut) {
        Round r = new Round();
        r.setStatus(statut);
        when(engine.currentRound(partie)).thenReturn(r);
    }

    @Test
    void avantLaFinDuPremierTourLIaPoseToujoursUnDisque() {
        phase(RoundStatus.PLACING);
        when(engine.hand(robot)).thenReturn(List.of(disque(DiscType.FLOWER)));
        when(engine.lapComplete(partie)).thenReturn(false);
        when(random.nextInt(1)).thenReturn(0);

        ia.forceMove(partie, robot);

        verify(engine).place(partie, robot, DiscType.FLOWER);
        verify(engine, never()).bid(any(), any(), anyInt());
    }

    @Test
    void ensuiteLIaPoseUnDisqueDansQuatreVingtPourCent() {
        phase(RoundStatus.PLACING);
        when(engine.hand(robot)).thenReturn(List.of(disque(DiscType.SKULL)));
        when(engine.lapComplete(partie)).thenReturn(true);
        when(random.nextInt(100)).thenReturn(79);
        when(random.nextInt(1)).thenReturn(0);

        ia.forceMove(partie, robot);

        verify(engine).place(partie, robot, DiscType.SKULL);
    }

    @Test
    void ensuiteLIaLanceUneEnchereDansVingtPourCent() {
        phase(RoundStatus.PLACING);
        when(engine.hand(robot)).thenReturn(List.of(disque(DiscType.FLOWER)));
        when(engine.lapComplete(partie)).thenReturn(true);
        when(random.nextInt(100)).thenReturn(80);
        when(engine.placedCount(robot)).thenReturn(2);

        ia.forceMove(partie, robot);

        verify(engine).bid(partie, robot, 2);
        verify(engine, never()).place(any(), any(), any());
    }

    @Test
    void sansDisqueEnMainLIaEstObligeeDEncherir() {
        phase(RoundStatus.PLACING);
        when(engine.hand(robot)).thenReturn(List.of());
        when(engine.placedCount(robot)).thenReturn(4);

        ia.forceMove(partie, robot);

        verify(engine).bid(partie, robot, 4);
    }

    @Test
    void sansCraneLIaSurencheritDansSoixanteDixPourCent() {
        Round r = new Round();
        r.setStatus(RoundStatus.BIDDING);
        when(engine.currentRound(partie)).thenReturn(r);
        when(engine.currentBid(r)).thenReturn(2);
        when(engine.pileHasSkull(robot)).thenReturn(false);
        when(engine.discsOnTable(partie)).thenReturn(6);
        when(random.nextInt(100)).thenReturn(69);

        ia.forceMove(partie, robot);

        verify(engine).bid(partie, robot, 3);
    }

    @Test
    void avecUnCraneLIaSeRetireDansQuatreVingtPourCent() {
        Round r = new Round();
        r.setStatus(RoundStatus.BIDDING);
        when(engine.currentRound(partie)).thenReturn(r);
        when(engine.currentBid(r)).thenReturn(2);
        when(engine.pileHasSkull(robot)).thenReturn(true);
        when(engine.discsOnTable(partie)).thenReturn(6);
        when(random.nextInt(100)).thenReturn(20);

        ia.forceMove(partie, robot);

        verify(engine).fold(partie, robot);
        verify(engine, never()).bid(any(), any(), anyInt());
    }

    @Test
    void lIaNEncheritJamaisPlusQueLesDisquesSurLaTable() {
        Round r = new Round();
        r.setStatus(RoundStatus.BIDDING);
        when(engine.currentRound(partie)).thenReturn(r);
        when(engine.currentBid(r)).thenReturn(6);
        when(engine.pileHasSkull(robot)).thenReturn(false);
        when(engine.discsOnTable(partie)).thenReturn(6);

        ia.forceMove(partie, robot);

        verify(engine).fold(partie, robot);
    }

    @Test
    void enDefiLIaRetourneDAbordSaProprePile() {
        phase(RoundStatus.CHALLENGE);
        when(engine.hiddenPile(robot)).thenReturn(List.of(disque(DiscType.FLOWER)));

        ia.forceMove(partie, robot);

        verify(engine).reveal(partie, robot, null);
    }

    @Test
    void saPileRetourneeLIaRetourneChezUnAdversaire() {
        phase(RoundStatus.CHALLENGE);
        when(engine.hiddenPile(robot)).thenReturn(List.of());
        when(engine.hiddenPile(adversaire)).thenReturn(List.of(disque(DiscType.FLOWER)));
        when(random.nextInt(1)).thenReturn(0);

        ia.forceMove(partie, robot);

        verify(engine).reveal(partie, robot, 2);
    }

    @Test
    void lIaNeJouePasALaPlaceDUnHumain() {
        when(engine.currentPlayer(partie)).thenReturn(adversaire);

        ia.play(partie);

        verify(engine, never()).place(any(), any(), any());
        verify(engine, never()).bid(any(), any(), anyInt());
        verify(engine, never()).fold(any(), any());
        verify(engine, never()).reveal(any(), any(), any());
    }
}
