package fr.miage.skull.ladderservice;

import fr.miage.skull.ladderservice.model.GameRecord;
import fr.miage.skull.ladderservice.model.GameRecordPlayer;
import fr.miage.skull.ladderservice.model.PlayerStats;
import fr.miage.skull.ladderservice.repository.GameRecordRepository;
import fr.miage.skull.ladderservice.repository.PlayerStatsRepository;
import fr.miage.skull.ladderservice.service.LadderService;
import fr.miage.skull.ladderservice.service.LadderService.GameView;
import fr.miage.skull.ladderservice.service.LadderService.RankingEntry;
import fr.miage.skull.ladderservice.service.LadderService.StatsView;
import fr.miage.skull.ladderservice.service.ResultService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LadderServiceTests {

    @Mock ResultService resultService;
    @Mock GameRecordRepository records;
    @Mock PlayerStatsRepository stats;

    @InjectMocks LadderService service;

    private PlayerStats statistiques(String pseudo, int parties, int victoires) {
        PlayerStats s = new PlayerStats();
        s.setUserId(UUID.randomUUID());
        s.setUsername(pseudo);
        s.setGamesPlayed(parties);
        s.setWins(victoires);
        return s;
    }

    private GameRecord partieAvec(UUID joueur) {
        GameRecordPlayer p = new GameRecordPlayer();
        p.setUserId(joueur);
        p.setDisplayName("Alice");
        GameRecord r = new GameRecord();
        r.setGameId(UUID.randomUUID());
        r.setFinishedAt(Instant.now());
        r.addPlayer(p);
        return r;
    }

    private int statut(ResponseStatusException e) {
        return e.getStatusCode().value();
    }

    @Test
    void leRatioEstVictoiresSurParties() {
        assertEquals(0.25, statistiques("Alice", 4, 1).ratio());
    }

    @Test
    void leRatioVautZeroSansPartie() {
        assertEquals(0.0, statistiques("Alice", 0, 0).ratio());
    }

    @Test
    void lesStatistiquesDUnJoueurSontRenvoyees() {
        PlayerStats alice = statistiques("Alice", 10, 4);
        when(stats.findById(alice.getUserId())).thenReturn(Optional.of(alice));

        StatsView vue = service.stats(alice.getUserId());

        assertEquals(10, vue.gamesPlayed());
        assertEquals(4, vue.wins());
        assertEquals(0.4, vue.ratio());
    }

    @Test
    void unJoueurSansPartieRenvoie404() {
        UUID inconnu = UUID.randomUUID();
        when(stats.findById(inconnu)).thenReturn(Optional.empty());

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> service.stats(inconnu));

        assertEquals(404, statut(e));
    }

    @Test
    void leClassementNumeroteLesJoueursDansLOrdre() {
        when(stats.rankByWins(any(Pageable.class))).thenReturn(List.of(
                statistiques("Alice", 10, 6), statistiques("Bob", 8, 3)));

        List<RankingEntry> classement = service.ranking("wins", 10);

        assertEquals(1, classement.get(0).rank());
        assertEquals("Alice", classement.get(0).username());
        assertEquals(2, classement.get(1).rank());
        assertEquals("Bob", classement.get(1).username());
    }

    @Test
    void leClassementParRatioUtiliseLeBonTri() {
        when(stats.rankByRatio(any(Pageable.class))).thenReturn(List.of(statistiques("Bob", 2, 2)));

        List<RankingEntry> classement = service.ranking("ratio", 10);

        assertEquals(1.0, classement.get(0).ratio());
        verify(stats, never()).rankByWins(any());
    }

    @Test
    void unTriInconnuEstRefuse() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.ranking("points", 10));

        assertEquals(400, statut(e));
    }

    @Test
    void unParticipantPeutVoirLeDetailDeSaPartie() {
        UUID alice = UUID.randomUUID();
        GameRecord r = partieAvec(alice);
        when(records.findDetailByGameId(r.getGameId())).thenReturn(Optional.of(r));

        GameView vue = service.detail(r.getGameId(), alice.toString(), false);

        assertEquals(1, vue.players().size());
    }

    @Test
    void unAutreJoueurNePeutPasVoirLeDetail() {
        GameRecord r = partieAvec(UUID.randomUUID());
        when(records.findDetailByGameId(r.getGameId())).thenReturn(Optional.of(r));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.detail(r.getGameId(), UUID.randomUUID().toString(), false));

        assertEquals(403, statut(e));
    }

    @Test
    void lAdminPeutVoirLeDetailDeToutesLesParties() {
        GameRecord r = partieAvec(UUID.randomUUID());
        when(records.findDetailByGameId(r.getGameId())).thenReturn(Optional.of(r));

        GameView vue = service.detail(r.getGameId(), UUID.randomUUID().toString(), true);

        assertEquals(r.getGameId(), vue.gameId());
    }
}
