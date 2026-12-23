package fr.miage.skull.playerservice;

import fr.miage.skull.playerservice.config.TokenService;
import fr.miage.skull.playerservice.model.Player;
import fr.miage.skull.playerservice.repository.PlayerRepository;
import fr.miage.skull.playerservice.service.PlayerService;
import fr.miage.skull.playerservice.service.PlayerService.CreatePlayer;
import fr.miage.skull.playerservice.service.PlayerService.LoginRequest;
import fr.miage.skull.playerservice.service.PlayerService.LoginResponse;
import fr.miage.skull.playerservice.service.PlayerService.PlayerView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PlayerServiceTests {

    @Mock PlayerRepository repo;
    @Mock TokenService tokens;

    // vrai encodeur BCrypt : on vérifie que le mot de passe est bien haché
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private PlayerService service;

    @BeforeEach
    void setUp() {
        service = new PlayerService(repo, encoder, tokens);
    }

    private int statut(ResponseStatusException e) {
        return e.getStatusCode().value();
    }

    private Player joueur(String email, String motDePasse) {
        Player p = new Player();
        p.setId(UUID.randomUUID());
        p.setEmail(email);
        p.setUsername("Alice");
        p.setPassword(encoder.encode(motDePasse));
        return p;
    }

    @Test
    void uneInscriptionValideCreeUnJoueurNormal() {
        when(repo.existsByEmail("alice@skull.fr")).thenReturn(false);
        when(repo.existsByUsername("Alice")).thenReturn(false);
        when(repo.save(any(Player.class))).thenAnswer(appel -> appel.getArgument(0));

        PlayerView vue = service.create(new CreatePlayer("alice@skull.fr", "Alice", "skull123"));

        assertEquals("alice@skull.fr", vue.email());
        assertFalse(vue.admin());
        assertFalse(vue.banned());
    }

    @Test
    void leMotDePasseEstStockeHache() {
        when(repo.existsByEmail(any())).thenReturn(false);
        when(repo.existsByUsername(any())).thenReturn(false);
        when(repo.save(any(Player.class))).thenAnswer(appel -> appel.getArgument(0));

        service.create(new CreatePlayer("alice@skull.fr", "Alice", "skull123"));

        ArgumentCaptor<Player> enregistre = ArgumentCaptor.forClass(Player.class);
        verify(repo).save(enregistre.capture());
        assertNotEquals("skull123", enregistre.getValue().getPassword());
        assertTrue(encoder.matches("skull123", enregistre.getValue().getPassword()));
    }

    @Test
    void unEmailDejaPrisEstRefuse() {
        when(repo.existsByEmail("alice@skull.fr")).thenReturn(true);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.create(new CreatePlayer("alice@skull.fr", "Alice", "skull123")));

        assertEquals(409, statut(e));
        verify(repo, never()).save(any());
    }

    @Test
    void unPseudoDejaPrisEstRefuse() {
        when(repo.existsByEmail("alice@skull.fr")).thenReturn(false);
        when(repo.existsByUsername("Alice")).thenReturn(true);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.create(new CreatePlayer("alice@skull.fr", "Alice", "skull123")));

        assertEquals(409, statut(e));
    }

    @Test
    void unMotDePasseTropCourtEstRefuse() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.create(new CreatePlayer("alice@skull.fr", "Alice", "abc")));

        assertEquals(400, statut(e));
        verify(repo, never()).save(any());
    }

    @Test
    void unEmailVideEstRefuse() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.create(new CreatePlayer(" ", "Alice", "skull123")));

        assertEquals(400, statut(e));
    }

    @Test
    void uneConnexionValideRenvoieUnToken() {
        Player alice = joueur("alice@skull.fr", "skull123");
        when(repo.findByEmail("alice@skull.fr")).thenReturn(Optional.of(alice));
        when(tokens.issue(alice)).thenReturn("token-de-test");

        LoginResponse reponse = service.login(new LoginRequest("alice@skull.fr", "skull123"));

        assertEquals("token-de-test", reponse.token());
        assertEquals(alice.getId(), reponse.id());
    }

    @Test
    void unMauvaisMotDePasseEstRefuse() {
        Player alice = joueur("alice@skull.fr", "skull123");
        when(repo.findByEmail("alice@skull.fr")).thenReturn(Optional.of(alice));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.login(new LoginRequest("alice@skull.fr", "mauvais")));

        assertEquals(401, statut(e));
        verify(tokens, never()).issue(any());
    }

    @Test
    void unEmailInconnuEstRefuse() {
        when(repo.findByEmail("inconnu@skull.fr")).thenReturn(Optional.empty());

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.login(new LoginRequest("inconnu@skull.fr", "skull123")));

        assertEquals(401, statut(e));
    }

    @Test
    void unJoueurBanniNePeutPasSeConnecter() {
        Player alice = joueur("alice@skull.fr", "skull123");
        alice.setBanned(true);
        when(repo.findByEmail("alice@skull.fr")).thenReturn(Optional.of(alice));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.login(new LoginRequest("alice@skull.fr", "skull123")));

        assertEquals(403, statut(e));
        verify(tokens, never()).issue(any());
    }

    @Test
    void bannirPuisDebannirUnJoueur() {
        Player alice = joueur("alice@skull.fr", "skull123");
        when(repo.findById(alice.getId())).thenReturn(Optional.of(alice));
        when(repo.save(alice)).thenReturn(alice);

        assertTrue(service.ban(alice.getId()).banned());
        assertFalse(service.unban(alice.getId()).banned());
    }

    @Test
    void onNePeutPasBannirUnAdministrateur() {
        Player admin = joueur("admin@skull.fr", "admin123");
        admin.setAdmin(true);
        when(repo.findById(admin.getId())).thenReturn(Optional.of(admin));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.ban(admin.getId()));

        assertEquals(409, statut(e));
        assertFalse(admin.isBanned());
    }

    @Test
    void bannirUnJoueurInconnuRenvoie404() {
        UUID inconnu = UUID.randomUUID();
        when(repo.findById(inconnu)).thenReturn(Optional.empty());

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.ban(inconnu));

        assertEquals(404, statut(e));
    }
}
