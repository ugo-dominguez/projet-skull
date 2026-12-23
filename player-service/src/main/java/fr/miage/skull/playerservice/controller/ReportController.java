package fr.miage.skull.playerservice.controller;

import fr.miage.skull.playerservice.service.ReportService;
import fr.miage.skull.playerservice.service.ReportService.CreateReport;
import fr.miage.skull.playerservice.service.ReportService.ReportView;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/reports")
public class ReportController {

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReportView create(@AuthenticationPrincipal Jwt jwt, @RequestBody CreateReport req) {
        return reports.create(UUID.fromString(jwt.getSubject()), req);
    }

    @GetMapping
    public List<ReportView> listPending() {
        return reports.listPending();
    }

    @PutMapping("/{id}/ban")
    public ReportView ban(@PathVariable UUID id) {
        return reports.ban(id);
    }

    @PutMapping("/{id}/dismiss")
    public ReportView dismiss(@PathVariable UUID id) {
        return reports.dismiss(id);
    }
}