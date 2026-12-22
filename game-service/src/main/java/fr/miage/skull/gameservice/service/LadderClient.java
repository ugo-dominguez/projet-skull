package fr.miage.skull.gameservice.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
public class LadderClient {

    private static final Logger log = LoggerFactory.getLogger(LadderClient.class);

    public record PlayerResult(UUID userId, String displayName, boolean ai, int score,
                               int remainingDiscs, boolean winner, boolean hasLeft) {}
    public record GameResult(UUID gameId, Instant finishedAt, List<PlayerResult> players) {}

    private final RestClient http;
    private final ServiceTokenProvider tokens;

    public LadderClient(@Value("${services.ladder.url}") String ladderUrl, ServiceTokenProvider tokens) {
        this.http = RestClient.builder().baseUrl(ladderUrl).build();
        this.tokens = tokens;
    }

    public void sendResult(GameResult result) {
        try {
            http.post().uri("/games/results")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.issue())
                    .body(result).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.Conflict e) {
            log.info("Résultat déjà enregistré pour {}", result.gameId());
        }
    }
}