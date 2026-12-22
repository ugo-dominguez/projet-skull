package fr.miage.skull.marketservice;

import fr.miage.skull.marketservice.model.Skin;
import fr.miage.skull.marketservice.model.UserSkin;
import fr.miage.skull.marketservice.repository.SkinRepository;
import fr.miage.skull.marketservice.repository.UserSkinRepository;
import fr.miage.skull.marketservice.service.ChallengeService;
import fr.miage.skull.marketservice.service.ChallengeService.Challenge;
import fr.miage.skull.marketservice.service.ChallengeService.Result;
import fr.miage.skull.marketservice.service.SkinService;
import fr.miage.skull.marketservice.service.SkinService.ChallengeView;
import fr.miage.skull.marketservice.service.SkinService.CreateSkin;
import fr.miage.skull.marketservice.service.SkinService.OwnedSkinView;
import fr.miage.skull.marketservice.service.SkinService.PurchaseRequest;
import fr.miage.skull.marketservice.service.SkinService.SkinView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SkinServiceTests {

    // faux repositories et faux ChallengeService : pas de base de données
    @Mock SkinRepository skins;
    @Mock UserSkinRepository userSkins;
    @Mock ChallengeService challenges;

    @InjectMocks SkinService service;

    private final UUID joueur = UUID.randomUUID();
    private final UUID calcul = UUID.randomUUID();
    private Skin japon;

    @BeforeEach
    void setUp() {
        japon = new Skin();
        japon.setId(UUID.randomUUID());
        japon.setName("Japon");
        japon.setUnlocked(false);
    }

    private int statut(ResponseStatusException e) {
        return e.getStatusCode().value();
    }

    @Test
    void uneApparenceCreeeParLAdminEstVerrouillee() {
        when(skins.existsByName("Dragon")).thenReturn(false);
        when(skins.save(any(Skin.class))).thenAnswer(appel -> appel.getArgument(0));

        SkinView vue = service.create(new CreateSkin("Dragon", "Le feu du dragon", "img/skins/fire.png", "img/skins/dragon.png"));

        assertEquals("Dragon", vue.name());
        assertFalse(vue.unlocked());
    }

    @Test
    void creerUnNomDejaPrisEstRefuse() {
        when(skins.existsByName("Japon")).thenReturn(true);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.create(new CreateSkin("Japon", "", "", "")));

        assertEquals(409, statut(e));
        verify(skins, never()).save(any());
    }

    @Test
    void demanderUnCalculRenvoieLaQuestion() {
        when(skins.findById(japon.getId())).thenReturn(Optional.of(japon));
        when(challenges.create(joueur, japon.getId()))
                .thenReturn(new Challenge(calcul, joueur, japon.getId(), "7 + 5", 12));

        ChallengeView vue = service.challenge(joueur, japon.getId());

        assertEquals(calcul, vue.challengeId());
        assertEquals("7 + 5", vue.question());
    }

    @Test
    void pasDeCalculPourUneApparenceDejaDebloquee() {
        japon.setUnlocked(true);
        when(skins.findById(japon.getId())).thenReturn(Optional.of(japon));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.challenge(joueur, japon.getId()));

        assertEquals(409, statut(e));
        verify(challenges, never()).create(any(), any());
    }

    @Test
    void uneApparenceInconnueRenvoie404() {
        UUID inconnue = UUID.randomUUID();
        when(skins.findById(inconnue)).thenReturn(Optional.empty());

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.challenge(joueur, inconnue));

        assertEquals(404, statut(e));
    }

    @Test
    void unAchatAvecLaBonneReponseDebloqueLApparence() {
        when(skins.findById(japon.getId())).thenReturn(Optional.of(japon));
        when(challenges.check(calcul, joueur, japon.getId(), 12)).thenReturn(Result.CORRECT);
        when(userSkins.findByUserIdAndSkinId(joueur, japon.getId())).thenReturn(Optional.empty());

        SkinView vue = service.purchase(joueur, japon.getId(), new PurchaseRequest(calcul, 12));

        assertTrue(vue.unlocked());
        verify(skins).save(japon);
        verify(userSkins).save(any(UserSkin.class));
    }

    @Test
    void unAchatAvecUneMauvaiseReponseEstRefuse() {
        when(skins.findById(japon.getId())).thenReturn(Optional.of(japon));
        when(challenges.check(calcul, joueur, japon.getId(), 99)).thenReturn(Result.WRONG);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.purchase(joueur, japon.getId(), new PurchaseRequest(calcul, 99)));

        assertEquals(400, statut(e));
        assertFalse(japon.isUnlocked());
        verify(skins, never()).save(any());
    }

    @Test
    void unAchatAvecUnCalculInconnuEstRefuse() {
        when(skins.findById(japon.getId())).thenReturn(Optional.of(japon));
        when(challenges.check(calcul, joueur, japon.getId(), 12)).thenReturn(Result.UNKNOWN);

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.purchase(joueur, japon.getId(), new PurchaseRequest(calcul, 12)));

        assertEquals(400, statut(e));
        assertFalse(japon.isUnlocked());
    }

    @Test
    void unAchatSansReponseEstRefuse() {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.purchase(joueur, japon.getId(), new PurchaseRequest(calcul, null)));

        assertEquals(400, statut(e));
        verify(challenges, never()).check(any(), any(), any(), anyInt());
    }

    @Test
    void onNePeutPasEquiperUneApparenceVerrouillee() {
        when(skins.findById(japon.getId())).thenReturn(Optional.of(japon));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.equip(joueur, japon.getId()));

        assertEquals(403, statut(e));
        verify(userSkins, never()).save(any());
    }

    @Test
    void equiperUneApparenceDesequipeLAncienne() {
        japon.setUnlocked(true);
        UserSkin ancienne = new UserSkin();
        ancienne.setEquipped(true);
        when(skins.findById(japon.getId())).thenReturn(Optional.of(japon));
        when(userSkins.findByUserIdAndSkinId(joueur, japon.getId())).thenReturn(Optional.empty());
        when(userSkins.findByUserIdAndEquippedTrue(joueur)).thenReturn(Optional.of(ancienne));

        OwnedSkinView vue = service.equip(joueur, japon.getId());

        assertTrue(vue.equipped());
        assertFalse(ancienne.isEquipped());
        verify(userSkins).save(any(UserSkin.class));
    }

    @Test
    void uneApparenceNonPossedeeEstRefuseeEnPartie() {
        when(userSkins.findByUserIdAndSkinId(joueur, japon.getId())).thenReturn(Optional.empty());

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.requireOwned(joueur, japon.getId()));

        assertEquals(404, statut(e));
    }
}
