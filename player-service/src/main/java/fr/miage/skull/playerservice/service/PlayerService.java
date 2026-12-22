package fr.miage.skull.playerservice.service;

import fr.miage.skull.playerservice.config.TokenService;
import fr.miage.skull.playerservice.model.Player;
import fr.miage.skull.playerservice.repository.PlayerRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class PlayerService {

    public record CreatePlayer(String email, String username, String password) {}
    public record LoginRequest(String email, String password) {}
    public record PlayerView(UUID id, String email, String username, boolean admin, boolean banned) {}
    public record LoginResponse(UUID id, String email, String username, boolean admin, String token) {}

    private final PlayerRepository repo;
    private final PasswordEncoder encoder;
    private final TokenService tokens;

    public PlayerService(PlayerRepository repo, PasswordEncoder encoder, TokenService tokens) {
        this.repo = repo;
        this.encoder = encoder;
        this.tokens = tokens;
    }

    @Transactional
    public PlayerView create(CreatePlayer req) {
        if (req.email() == null || req.email().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email requis");
        }
        if (req.username() == null || req.username().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username requis");
        }
        if (req.password() == null || req.password().length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mot de passe trop court (min 6)");
        }
        if (repo.existsByEmail(req.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email déjà utilisé");
        }
        if (repo.existsByUsername(req.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Pseudo déjà utilisé");
        }
        Player p = new Player();
        p.setEmail(req.email());
        p.setUsername(req.username());
        p.setPassword(encoder.encode(req.password()));
        p.setAdmin(false);
        p.setBanned(false);
        return toView(repo.save(p));
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest req) {
        Player p = repo.findByEmail(req.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides"));
        if (!encoder.matches(req.password(), p.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Identifiants invalides");
        }
        if (p.isBanned()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Compte banni");
        }
        return new LoginResponse(p.getId(), p.getEmail(), p.getUsername(), p.isAdmin(), tokens.issue(p));
    }

    @Transactional(readOnly = true)
    public PlayerView get(UUID id) {
        return toView(find(id, "Joueur inconnu"));
    }

    @Transactional(readOnly = true)
    public List<PlayerView> list() {
        return repo.findAll().stream().map(PlayerService::toView).toList();
    }

    @Transactional
    public PlayerView ban(UUID id) {
        Player target = find(id, "Joueur inconnu");
        if (target.isAdmin()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Impossible de bannir un administrateur");
        }
        target.setBanned(true);
        return toView(repo.save(target));
    }

    @Transactional
    public PlayerView unban(UUID id) {
        Player target = find(id, "Joueur inconnu");
        target.setBanned(false);
        return toView(repo.save(target));
    }

    private Player find(UUID id, String message) {
        return repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, message));
    }

    private static PlayerView toView(Player p) {
        return new PlayerView(p.getId(), p.getEmail(), p.getUsername(), p.isAdmin(), p.isBanned());
    }
}