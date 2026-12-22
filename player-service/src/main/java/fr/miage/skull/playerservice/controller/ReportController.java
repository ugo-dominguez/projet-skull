package fr.miage.skull.playerservice.controller;

import fr.miage.skull.playerservice.model.Player;
import fr.miage.skull.playerservice.model.Report;
import fr.miage.skull.playerservice.model.ReportStatus;
import fr.miage.skull.playerservice.repository.PlayerRepository;
import fr.miage.skull.playerservice.repository.ReportRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/reports")
public class ReportController {

    record CreateReport(UUID reportedId, UUID gameId, String reason) {}
    record ReportView(UUID id, UUID reporterId, String reporterName,
                      UUID reportedId, String reportedName,
                      UUID gameId, String reason, Instant date, ReportStatus status) {}

    private final ReportRepository reports;
    private final PlayerRepository players;

    public ReportController(ReportRepository reports, PlayerRepository players) {
        this.reports = reports;
        this.players = players;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ReportView create(@AuthenticationPrincipal Jwt jwt, @RequestBody CreateReport req) {
        if (req.reportedId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Joueur signalé requis");
        }
        if (req.reason() == null || req.reason().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Raison requise");
        }
        UUID reporterId = UUID.fromString(jwt.getSubject());
        if (reporterId.equals(req.reportedId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vous ne pouvez pas vous signaler");
        }
        Player reporter = players.findById(reporterId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Signaleur inconnu"));
        Player reported = players.findById(req.reportedId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Joueur signalé inconnu"));

        Report r = new Report();
        r.setReporter(reporter);
        r.setReported(reported);
        r.setGameId(req.gameId());
        r.setReason(req.reason().trim());
        r.setReportDate(Instant.now());
        r.setStatus(ReportStatus.PENDING);
        return toView(reports.save(r));
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<ReportView> listPending() {
        return reports.findByStatusOrderByReportDateDesc(ReportStatus.PENDING)
                .stream().map(ReportController::toView).toList();
    }

    @PutMapping("/{id}/ban")
    @Transactional
    public ReportView ban(@PathVariable UUID id) {
        Report r = findPending(id);
        Player reported = r.getReported();
        if (reported.isAdmin()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Impossible de bannir un administrateur");
        }
        reported.setBanned(true);
        players.save(reported);
        r.setStatus(ReportStatus.REVIEWED);
        return toView(reports.save(r));
    }

    @PutMapping("/{id}/dismiss")
    @Transactional
    public ReportView dismiss(@PathVariable UUID id) {
        Report r = findPending(id);
        r.setStatus(ReportStatus.DISMISSED);
        return toView(reports.save(r));
    }

    private Report findPending(UUID id) {
        Report r = reports.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Signalement inconnu"));
        if (r.getStatus() != ReportStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Signalement déjà traité");
        }
        return r;
    }

    private static ReportView toView(Report r) {
        return new ReportView(r.getId(), r.getReporter().getId(), r.getReporter().getUsername(),
                r.getReported().getId(), r.getReported().getUsername(),
                r.getGameId(), r.getReason(), r.getReportDate(), r.getStatus());
    }
}