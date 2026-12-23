package fr.miage.skull.playerservice;

import fr.miage.skull.playerservice.model.Player;
import fr.miage.skull.playerservice.model.Report;
import fr.miage.skull.playerservice.model.ReportStatus;
import fr.miage.skull.playerservice.repository.PlayerRepository;
import fr.miage.skull.playerservice.repository.ReportRepository;
import fr.miage.skull.playerservice.service.ReportService;
import fr.miage.skull.playerservice.service.ReportService.CreateReport;
import fr.miage.skull.playerservice.service.ReportService.ReportView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportServiceTests {

    @Mock ReportRepository reports;
    @Mock PlayerRepository players;

    @InjectMocks ReportService service;

    private Player alice;
    private Player bob;

    @BeforeEach
    void setUp() {
        alice = joueur("Alice");
        bob = joueur("Bob");
    }

    private Player joueur(String pseudo) {
        Player p = new Player();
        p.setId(UUID.randomUUID());
        p.setUsername(pseudo);
        return p;
    }

    private Report signalement(ReportStatus statut) {
        Report r = new Report();
        r.setId(UUID.randomUUID());
        r.setReporter(alice);
        r.setReported(bob);
        r.setReason("Triche");
        r.setReportDate(Instant.now());
        r.setStatus(statut);
        return r;
    }

    private int statut(ResponseStatusException e) {
        return e.getStatusCode().value();
    }

    @Test
    void unSignalementEstCreeEnAttente() {
        when(players.findById(alice.getId())).thenReturn(Optional.of(alice));
        when(players.findById(bob.getId())).thenReturn(Optional.of(bob));
        when(reports.save(any(Report.class))).thenAnswer(appel -> appel.getArgument(0));

        ReportView vue = service.create(alice.getId(), new CreateReport(bob.getId(), null, "  Triche  "));

        assertEquals(ReportStatus.PENDING, vue.status());
        assertEquals("Bob", vue.reportedName());
        assertEquals("Triche", vue.reason());
    }

    @Test
    void onNePeutPasSeSignalerSoiMeme() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.create(alice.getId(), new CreateReport(alice.getId(), null, "Triche")));

        assertEquals(400, statut(e));
        verify(reports, never()).save(any());
    }

    @Test
    void uneRaisonEstObligatoire() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.create(alice.getId(), new CreateReport(bob.getId(), null, " ")));

        assertEquals(400, statut(e));
    }

    @Test
    void signalerUnJoueurInconnuRenvoie404() {
        UUID inconnu = UUID.randomUUID();
        when(players.findById(alice.getId())).thenReturn(Optional.of(alice));
        when(players.findById(inconnu)).thenReturn(Optional.empty());

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.create(alice.getId(), new CreateReport(inconnu, null, "Triche")));

        assertEquals(404, statut(e));
    }

    @Test
    void bannirDepuisUnSignalementBannitLeJoueur() {
        Report r = signalement(ReportStatus.PENDING);
        when(reports.findById(r.getId())).thenReturn(Optional.of(r));
        when(reports.save(r)).thenReturn(r);

        ReportView vue = service.ban(r.getId());

        assertTrue(bob.isBanned());
        assertEquals(ReportStatus.REVIEWED, vue.status());
        verify(players).save(bob);
    }

    @Test
    void classerSansSuiteNeBannitPas() {
        Report r = signalement(ReportStatus.PENDING);
        when(reports.findById(r.getId())).thenReturn(Optional.of(r));
        when(reports.save(r)).thenReturn(r);

        ReportView vue = service.dismiss(r.getId());

        assertFalse(bob.isBanned());
        assertEquals(ReportStatus.DISMISSED, vue.status());
        verify(players, never()).save(any());
    }

    @Test
    void unSignalementDejaTraiteNePeutPasEtreRetraite() {
        Report r = signalement(ReportStatus.DISMISSED);
        when(reports.findById(r.getId())).thenReturn(Optional.of(r));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.ban(r.getId()));

        assertEquals(409, statut(e));
        assertFalse(bob.isBanned());
    }

    @Test
    void onNePeutPasBannirUnAdministrateurSignale() {
        bob.setAdmin(true);
        Report r = signalement(ReportStatus.PENDING);
        when(reports.findById(r.getId())).thenReturn(Optional.of(r));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.ban(r.getId()));

        assertEquals(409, statut(e));
        assertFalse(bob.isBanned());
    }

    @Test
    void unSignalementInconnuRenvoie404() {
        UUID inconnu = UUID.randomUUID();
        when(reports.findById(inconnu)).thenReturn(Optional.empty());

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.dismiss(inconnu));

        assertEquals(404, statut(e));
    }
}
