package fr.miage.skull.playerservice.config;

import fr.miage.skull.playerservice.repository.PlayerRepository;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class LocalSessionValidator implements OAuth2TokenValidator<Jwt> {

    private final PlayerRepository players;

    public LocalSessionValidator(PlayerRepository players) {
        this.players = players;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        if (JwtConfig.isService(jwt)) return OAuth2TokenValidatorResult.success();
        try {
            UUID id = UUID.fromString(jwt.getSubject());
            if (players.findById(id).map(p -> !p.isBanned()).orElse(false)) {
                return OAuth2TokenValidatorResult.success();
            }
        } catch (IllegalArgumentException ignored) { }
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error("invalid_token", "Compte banni ou inconnu", null));
    }
}