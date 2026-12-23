package fr.miage.skull.ladderservice.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RemoteSessionValidator implements OAuth2TokenValidator<Jwt> {

    private static final Logger log = LoggerFactory.getLogger(RemoteSessionValidator.class);
    private static final long TTL_MS = 30_000;

    private final RestClient http;
    private final Map<String, Long> validUntil = new ConcurrentHashMap<>();

    public RemoteSessionValidator(@Value("${services.player.url}") String playerUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(2));
        this.http = RestClient.builder().baseUrl(playerUrl).requestFactory(factory).build();
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        if (JwtConfig.isService(jwt)) return OAuth2TokenValidatorResult.success();

        String token = jwt.getTokenValue();
        long now = System.currentTimeMillis();
        Long until = validUntil.get(token);
        if (until != null && until > now) return OAuth2TokenValidatorResult.success();

        try {
            http.get().uri("/players/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve().toBodilessEntity();
            if (validUntil.size() > 10_000) validUntil.clear();
            validUntil.put(token, now + TTL_MS);
            return OAuth2TokenValidatorResult.success();
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 401 || e.getStatusCode().value() == 403) {
                validUntil.remove(token);
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "Session invalide ou compte banni", null));
            }
            log.warn("Vérification de session : réponse inattendue {}", e.getStatusCode());
            return OAuth2TokenValidatorResult.success();
        } catch (RestClientException e) {
            log.warn("PlayerService injoignable, vérification de ban ignorée : {}", e.getMessage());
            return OAuth2TokenValidatorResult.success();
        }
    }
}