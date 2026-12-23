package fr.miage.skull.ladderservice;

import fr.miage.skull.ladderservice.model.GameRecord;
import fr.miage.skull.ladderservice.model.PlayerStats;
import fr.miage.skull.ladderservice.repository.GameRecordRepository;
import fr.miage.skull.ladderservice.repository.PlayerStatsRepository;
import fr.miage.skull.ladderservice.service.ResultService;
import fr.miage.skull.ladderservice.service.ResultService.GameResult;
import fr.miage.skull.ladderservice.service.ResultService.PlayerResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResultServiceTests {

    @Mock GameRecordRepository records;
    @Mock PlayerStatsRepository stats;

    @InjectMocks ResultService service;

    private final UUID partie = UUID.randomUUID();
    private final UUID alice = UUID.randomUUID();
    private final UUID bob = UUID.randomUUID();

    private int statut(ResponseStatusException e) {
        return e.getStatusCode().value();
    }

    @Test
    void lesStatistiquesDesJoueursSontMisesAJour() {
        PlayerStats statsAlice = new PlayerStats();
        statsAlice.setUserId(alice);
        statsAlice.setGamesPlayed(3);
        statsAlice.setWins(1);
        when(records.existsByGameId(partie)).thenReturn(false);
        when(stats.findById(alice)).thenReturn(Optional.of(statsAlice));
        when(stats.findById(bob)).thenReturn(Optional.empty());
        when(records.save(any(GameRecord.class))).thenAnswer(appel -> appel.getArgument(0));

        service.record(new GameResult(partie, Instant.now(), List.of(
                new PlayerResult(alice, "Alice", false, 2, 3, true, false),
                new PlayerResult(bob, "Bob", false, 0, 1, false, false))));

        assertEquals(4, statsAlice.getGamesPlayed());
        assertEquals(2, statsAlice.getWins());
        verify(stats, times(2)).save(any(PlayerStats.class));
    }

    @Test
    void unNouveauJoueurObtientSesPremieresStatistiques() {
        when(records.existsByGameId(partie)).thenReturn(false);
        when(stats.findById(bob)).thenReturn(Optional.empty());
        when(records.save(any(GameRecord.class))).thenAnswer(appel -> appel.getArgument(0));

        service.record(new GameResult(partie, Instant.now(), List.of(
                new PlayerResult(bob, "Bob", false, 0, 1, false, false))));

        ArgumentCaptor<PlayerStats> enregistre = ArgumentCaptor.forClass(PlayerStats.class);
        verify(stats).save(enregistre.capture());
        assertEquals(1, enregistre.getValue().getGamesPlayed());
        assertEquals(0, enregistre.getValue().getWins());
        assertEquals("Bob", enregistre.getValue().getUsername());
    }

    @Test
    void lesIANOntPasDeStatistiques() {
        when(records.existsByGameId(partie)).thenReturn(false);
        when(records.save(any(GameRecord.class))).thenAnswer(appel -> appel.getArgument(0));

        GameRecord rec = service.record(new GameResult(partie, Instant.now(), List.of(
                new PlayerResult(null, "IA 1", true, 2, 4, true, false))));

        assertEquals(1, rec.getPlayers().size());
        assertNull(rec.getPlayers().get(0).getUserId());
        verify(stats, never()).save(any());
    }

    @Test
    void unJoueurPartiNEstPasCompteVainqueur() {
        when(records.existsByGameId(partie)).thenReturn(false);
        when(stats.findById(alice)).thenReturn(Optional.empty());
        when(records.save(any(GameRecord.class))).thenAnswer(appel -> appel.getArgument(0));

        service.record(new GameResult(partie, Instant.now(), List.of(
                new PlayerResult(alice, "Alice", false, 0, 4, false, true))));

        ArgumentCaptor<PlayerStats> enregistre = ArgumentCaptor.forClass(PlayerStats.class);
        verify(stats).save(enregistre.capture());
        assertEquals(1, enregistre.getValue().getGamesPlayed());
        assertEquals(0, enregistre.getValue().getWins());
    }

    @Test
    void unePartieDejaEnregistreeEstRefusee() {
        when(records.existsByGameId(partie)).thenReturn(true);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.record(new GameResult(partie, Instant.now(), List.of(
                        new PlayerResult(alice, "Alice", false, 2, 3, true, false)))));

        assertEquals(409, statut(e));
        verify(records, never()).save(any());
    }

    @Test
    void unePartieSansJoueurEstRefusee() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.record(new GameResult(partie, Instant.now(), List.of())));

        assertEquals(400, statut(e));
    }
}
