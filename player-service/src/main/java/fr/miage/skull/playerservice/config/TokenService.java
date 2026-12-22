package fr.miage.skull.playerservice.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import fr.miage.skull.playerservice.model.Player;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class TokenService {

    private static final Duration TTL = Duration.ofHours(1);
    private final JwtEncoder encoder;

    public TokenService(SecretKey jwtKey) {
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(jwtKey));
    }

    public String issue(Player p) {
        Instant now = Instant.now();
        List<String> roles = p.isAdmin() ? List.of("PLAYER", "ADMIN") : List.of("PLAYER");
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtConfig.ISSUER)
                .subject(p.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(TTL))
                .claim("username", p.getUsername())
                .claim("roles", roles)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}