package fr.miage.skull.gameservice.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.UUID;

@Component
public class MarketClient {

    private final RestClient http;
    private final ServiceTokenProvider tokens;

    public MarketClient(@Value("${services.market.url}") String url, ServiceTokenProvider tokens) {
        SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofSeconds(2));
        f.setReadTimeout(Duration.ofSeconds(3));
        this.http = RestClient.builder().baseUrl(url).requestFactory(f).build();
        this.tokens = tokens;
    }

    public boolean owns(UUID userId, UUID skinId) {
        try {
            http.get().uri("/internal/users/{u}/skins/{s}", userId, skinId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.issue())
                    .retrieve().toBodilessEntity();
            return true;
        } catch (HttpClientErrorException.NotFound e) {
            return false;
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Boutique indisponible, réessayez plus tard");
        }
    }
}