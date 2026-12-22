package fr.miage.skull.marketservice.controller;

import fr.miage.skull.marketservice.model.Skin;
import fr.miage.skull.marketservice.model.UserSkin;
import fr.miage.skull.marketservice.repository.SkinRepository;
import fr.miage.skull.marketservice.repository.UserSkinRepository;
import fr.miage.skull.marketservice.service.ChallengeService;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.UUID;

@RestController
public class SkinController {
    record CreateSkin(String name, String description, String flowerImage, String skullImage) {}
    record SkinView(UUID id, String name, String description, String flowerImage, String skullImage,
                    boolean unlocked) {}
    record OwnedSkinView(UUID skinId, String name, boolean equipped) {}
    record ChallengeView(UUID challengeId, String question) {}
    record PurchaseRequest(UUID challengeId, Integer answer) {}

    private final SkinRepository skins;
    private final UserSkinRepository userSkins;
    private final ChallengeService challenges;

    public SkinController(SkinRepository skins, UserSkinRepository userSkins, ChallengeService challenges) {
        this.skins = skins;
        this.userSkins = userSkins;
        this.challenges = challenges;
    }

    private static SkinView toView(Skin s) {
        return new SkinView(s.getId(), s.getName(), s.getDescription(),
                s.getFlowerImage(), s.getSkullImage(), s.isUnlocked());
    }

    private Skin findSkin(UUID skinId) {
        return skins.findById(skinId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Skin inconnu"));
    }

    // --- Création (réservée aux admins dans SecurityConfig) ---
    @PostMapping("/skins")
    public SkinView create(@RequestBody CreateSkin req) {
        if (skins.existsByName(req.name())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Skin déjà existant");
        }
        Skin s = new Skin();
        s.setName(req.name());
        s.setDescription(req.description());
        s.setFlowerImage(req.flowerImage());
        s.setSkullImage(req.skullImage());
        s.setUnlocked(false);
        return toView(skins.save(s));
    }

    @GetMapping("/skins")
    public List<SkinView> list() {
        return skins.findAll().stream().map(SkinController::toView).toList();
    }

    // --- Achat, étape 1 : le serveur génère un calcul ---
    @PostMapping("/skins/{skinId}/challenge")
    public ChallengeView challenge(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID skinId) {
        UUID userId = UUID.fromString(jwt.getSubject());
        Skin skin = findSkin(skinId);
        if (skin.isUnlocked()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Apparence déjà débloquée");
        }
        ChallengeService.Challenge c = challenges.create(userId, skinId);
        return new ChallengeView(c.id(), c.question());
    }

    // --- Achat, étape 2 : le joueur envoie sa réponse ---
    @PostMapping("/skins/{skinId}/purchase")
    @Transactional
    public SkinView purchase(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID skinId,
                             @RequestBody PurchaseRequest req) {
        UUID userId = UUID.fromString(jwt.getSubject());
        if (req.challengeId() == null || req.answer() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "challengeId et answer sont requis");
        }
        Skin skin = findSkin(skinId);

        switch (challenges.check(req.challengeId(), userId, skinId, req.answer())) {
            case UNKNOWN -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Calcul inconnu ou déjà utilisé, demandez-en un nouveau");
            case WRONG -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Mauvaise réponse, achat refusé");
            case CORRECT -> { /* on continue */ }
        }

        // Paiement validé : l'apparence devient disponible pour tous les joueurs
        skin.setUnlocked(true);
        skins.save(skin);
        if (userSkins.findByUserIdAndSkinId(userId, skinId).isEmpty()) {
            UserSkin us = new UserSkin();
            us.setUserId(userId);
            us.setSkin(skin);
            us.setEquipped(false);
            userSkins.save(us);
        }
        return toView(skin);
    }

    @GetMapping("/me/skins")
    @Transactional(readOnly = true)
    public List<OwnedSkinView> owned(@AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return userSkins.findByUserId(userId).stream()
                .map(us -> new OwnedSkinView(us.getSkin().getId(), us.getSkin().getName(), us.isEquipped()))
                .toList();
    }

    // --- Équiper : possible pour toute apparence débloquée ---
    @PutMapping("/me/skins/{skinId}/equip")
    @Transactional
    public OwnedSkinView equip(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID skinId) {
        UUID userId = UUID.fromString(jwt.getSubject());
        Skin skin = findSkin(skinId);
        if (!skin.isUnlocked()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Apparence pas encore débloquée");
        }
        UserSkin target = userSkins.findByUserIdAndSkinId(userId, skinId).orElseGet(() -> {
            UserSkin us = new UserSkin();
            us.setUserId(userId);
            us.setSkin(skin);
            return us;
        });
        userSkins.findByUserIdAndEquippedTrue(userId).ifPresent(cur -> cur.setEquipped(false));
        target.setEquipped(true);
        userSkins.save(target);
        return new OwnedSkinView(skinId, skin.getName(), true);
    }

    @GetMapping("/internal/users/{userId}/skins/{skinId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void owns(@PathVariable UUID userId, @PathVariable UUID skinId) {
        if (userSkins.findByUserIdAndSkinId(userId, skinId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Skin non possédé");
        }
    }
}