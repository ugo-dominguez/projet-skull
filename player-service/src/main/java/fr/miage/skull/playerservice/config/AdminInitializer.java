package fr.miage.skull.playerservice.config;

import fr.miage.skull.playerservice.model.Player;
import fr.miage.skull.playerservice.repository.PlayerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);
    private static final String ADMIN_USERNAME = "admin";

    private final PlayerRepository repo;
    private final PasswordEncoder encoder;
    private final String adminEmail;
    private final String adminPassword;

    public AdminInitializer(PlayerRepository repo, PasswordEncoder encoder,
                            @Value("${admin.email:admin@skull.fr}") String adminEmail,
                            @Value("${admin.password}") String adminPassword) {
        this.repo = repo;
        this.encoder = encoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        if (repo.existsByEmail(adminEmail)) {
            log.info("Admin déjà présent ({}), skip.", adminEmail);
            return;
        }
        Player admin = new Player();
        admin.setEmail(adminEmail);
        admin.setUsername(ADMIN_USERNAME);
        admin.setPassword(encoder.encode(adminPassword));
        admin.setAdmin(true);
        admin.setBanned(false);
        repo.save(admin);
        log.info("Compte admin créé : {}", adminEmail);
    }
}