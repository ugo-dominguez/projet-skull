package fr.miage.skull.marketservice.controller;

import fr.miage.skull.marketservice.service.SkinService;
import fr.miage.skull.marketservice.service.SkinService.ChallengeView;
import fr.miage.skull.marketservice.service.SkinService.CreateSkin;
import fr.miage.skull.marketservice.service.SkinService.OwnedSkinView;
import fr.miage.skull.marketservice.service.SkinService.PurchaseRequest;
import fr.miage.skull.marketservice.service.SkinService.SkinView;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class SkinController {

    private final SkinService skins;

    public SkinController(SkinService skins) {
        this.skins = skins;
    }

    private static UUID userId(Jwt jwt) { return UUID.fromString(jwt.getSubject()); }

    @PostMapping("/skins")
    public SkinView create(@RequestBody CreateSkin req) {
        return skins.create(req);
    }

    @GetMapping("/skins")
    public List<SkinView> list() {
        return skins.list();
    }

    @PostMapping("/skins/{skinId}/challenge")
    public ChallengeView challenge(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID skinId) {
        return skins.challenge(userId(jwt), skinId);
    }

    @PostMapping("/skins/{skinId}/purchase")
    public SkinView purchase(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID skinId,
                             @RequestBody PurchaseRequest req) {
        return skins.purchase(userId(jwt), skinId, req);
    }

    @GetMapping("/me/skins")
    public List<OwnedSkinView> owned(@AuthenticationPrincipal Jwt jwt) {
        return skins.owned(userId(jwt));
    }

    @PutMapping("/me/skins/{skinId}/equip")
    public OwnedSkinView equip(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID skinId) {
        return skins.equip(userId(jwt), skinId);
    }

    @GetMapping("/internal/users/{userId}/skins/{skinId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void owns(@PathVariable UUID userId, @PathVariable UUID skinId) {
        skins.requireOwned(userId, skinId);
    }
}