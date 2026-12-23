package fr.miage.skull.gameservice.service;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import fr.miage.skull.gameservice.config.JwtConfig;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.List;

@Component
public class ServiceTokenProvider {

    private final JwtEncoder encoder;

    public ServiceTokenProvider(SecretKey jwtKey) {
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(jwtKey));
    }

    public String issue() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .subject("game-service")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .claim("roles", List.of("SERVICE"))
                .build();
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}