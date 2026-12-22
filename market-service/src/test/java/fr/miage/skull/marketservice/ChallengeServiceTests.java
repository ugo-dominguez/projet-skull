package fr.miage.skull.marketservice;

import fr.miage.skull.marketservice.service.ChallengeService;
import fr.miage.skull.marketservice.service.ChallengeService.Challenge;
import fr.miage.skull.marketservice.service.ChallengeService.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ChallengeServiceTests {

    private ChallengeService service;
    private final UUID joueur = UUID.randomUUID();
    private final UUID apparence = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        // graine fixe : les calculs tirés sont toujours les mêmes d'un lancement à l'autre
        service = new ChallengeService(new Random(42));
    }

    private int resoudre(String question) {
        String[] morceaux = question.split(" ");
        int a = Integer.parseInt(morceaux[0]);
        int b = Integer.parseInt(morceaux[2]);
        return switch (morceaux[1]) {
            case "+" -> a + b;
            case "-" -> a - b;
            default -> a * b;
        };
    }

    @Test
    void laQuestionAUnFormatValide() {
        Challenge c = service.create(joueur, apparence);
        assertTrue(c.question().matches("\\d+ [+\\-×] \\d+"), "question : " + c.question());
    }

    @Test
    void lesNombresSontEntre2Et12() {
        for (int i = 0; i < 200; i++) {
            String[] morceaux = service.create(joueur, apparence).question().split(" ");
            int a = Integer.parseInt(morceaux[0]);
            int b = Integer.parseInt(morceaux[2]);
            assertTrue(a >= 2 && a <= 12 && b >= 2 && b <= 12);
        }
    }

    @Test
    void uneBonneReponseEstAcceptee() {
        Challenge c = service.create(joueur, apparence);
        assertEquals(Result.CORRECT, service.check(c.id(), joueur, apparence, resoudre(c.question())));
    }

    @Test
    void uneMauvaiseReponseEstRefusee() {
        Challenge c = service.create(joueur, apparence);
        assertEquals(Result.WRONG, service.check(c.id(), joueur, apparence, resoudre(c.question()) + 1));
    }

    @Test
    void unCalculNeSertQuUneFois() {
        Challenge c = service.create(joueur, apparence);
        int reponse = resoudre(c.question());
        assertEquals(Result.CORRECT, service.check(c.id(), joueur, apparence, reponse));
        assertEquals(Result.UNKNOWN, service.check(c.id(), joueur, apparence, reponse));
    }

    @Test
    void pasDeDeuxiemeEssaiApresUneMauvaiseReponse() {
        Challenge c = service.create(joueur, apparence);
        int reponse = resoudre(c.question());
        assertEquals(Result.WRONG, service.check(c.id(), joueur, apparence, reponse + 1));
        assertEquals(Result.UNKNOWN, service.check(c.id(), joueur, apparence, reponse));
    }

    @Test
    void unAutreJoueurNePeutPasUtiliserLeCalcul() {
        Challenge c = service.create(joueur, apparence);
        UUID autreJoueur = UUID.randomUUID();
        assertEquals(Result.UNKNOWN, service.check(c.id(), autreJoueur, apparence, resoudre(c.question())));
    }

    @Test
    void leCalculNeMarchePasPourUneAutreApparence() {
        Challenge c = service.create(joueur, apparence);
        UUID autreApparence = UUID.randomUUID();
        assertEquals(Result.UNKNOWN, service.check(c.id(), joueur, autreApparence, resoudre(c.question())));
    }

    @Test
    void unCalculInconnuEstRefuse() {
        assertEquals(Result.UNKNOWN, service.check(UUID.randomUUID(), joueur, apparence, 10));
    }

    @Test
    void uneSoustractionNeDonneJamaisUnNombreNegatif() {
        for (int i = 0; i < 200; i++) {
            Challenge c = service.create(joueur, apparence);
            assertTrue(c.answer() >= 0, "calcul négatif : " + c.question());
        }
    }
}
