package fr.miage.skull.marketservice.service;

import fr.miage.skull.marketservice.model.Skin;
import fr.miage.skull.marketservice.model.UserSkin;
import fr.miage.skull.marketservice.repository.SkinRepository;
import fr.miage.skull.marketservice.repository.UserSkinRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class SkinService {

    public record CreateSkin(String name, String description, String flowerImage, String skullImage) {}
    public record SkinView(UUID id, String name, String description, String flowerImage, String skullImage,
                           boolean unlocked) {}
    public record OwnedSkinView(UUID skinId, String name, boolean equipped) {}
    public record ChallengeView(UUID challengeId, String question) {}
    public record PurchaseRequest(UUID challengeId, Integer answer) {}

    private final SkinRepository skins;
    private final UserSkinRepository userSkins;
    private final ChallengeService challenges;

    public SkinService(SkinRepository skins, UserSkinRepository userSkins, ChallengeService challenges) {
        this.skins = skins;
        this.userSkins = userSkins;
        this.challenges = challenges;
    }

    @Transactional
    public SkinView create(CreateSkin req) {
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

    @Transactional(readOnly = true)
    public List<SkinView> list() {
        return skins.findAll().stream().map(SkinService::toView).toList();
    }

    public ChallengeView challenge(UUID userId, UUID skinId) {
        Skin skin = findSkin(skinId);
        if (skin.isUnlocked()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Apparence déjà débloquée");
        }
        ChallengeService.Challenge c = challenges.create(userId, skinId);
        return new ChallengeView(c.id(), c.question());
    }

    @Transactional
    public SkinView purchase(UUID userId, UUID skinId, PurchaseRequest req) {
        if (req.challengeId() == null || req.answer() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "challengeId et answer sont requis");
        }
        Skin skin = findSkin(skinId);

        switch (challenges.check(req.challengeId(), userId, skinId, req.answer())) {
            case UNKNOWN -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Calcul inconnu ou déjà utilisé, demandez-en un nouveau");
            case WRONG -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Mauvaise réponse, achat refusé");
            case CORRECT -> { }
        }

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

    @Transactional(readOnly = true)
    public List<OwnedSkinView> owned(UUID userId) {
        return userSkins.findByUserId(userId).stream()
                .map(us -> new OwnedSkinView(us.getSkin().getId(), us.getSkin().getName(), us.isEquipped()))
                .toList();
    }

    @Transactional
    public OwnedSkinView equip(UUID userId, UUID skinId) {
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

    @Transactional(readOnly = true)
    public void requireOwned(UUID userId, UUID skinId) {
        if (userSkins.findByUserIdAndSkinId(userId, skinId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Skin non possédé");
        }
    }

    private Skin findSkin(UUID skinId) {
        return skins.findById(skinId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Skin inconnu"));
    }

    private static SkinView toView(Skin s) {
        return new SkinView(s.getId(), s.getName(), s.getDescription(),
                s.getFlowerImage(), s.getSkullImage(), s.isUnlocked());
    }
}