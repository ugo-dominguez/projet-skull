package fr.miage.skull.marketservice.service;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;


@Service
public class ChallengeService {

    public record Challenge(UUID id, UUID userId, UUID skinId, String question, int answer) {}

    public enum Result { CORRECT, WRONG, UNKNOWN }

    private final Map<UUID, Challenge> pending = new ConcurrentHashMap<>();
    private final Random random;

    public ChallengeService() {
        this(new Random());
    }

    
    public ChallengeService(Random random) {
        this.random = random;
    }

    
    public Challenge create(UUID userId, UUID skinId) {
        int a = 2 + random.nextInt(11);   
        int b = 2 + random.nextInt(11);
        String question;
        int answer;
        switch (random.nextInt(3)) {
            case 0 -> { question = a + " + " + b; answer = a + b; }
            case 1 -> {
                int max = Math.max(a, b), min = Math.min(a, b);  
                question = max + " - " + min; answer = max - min;
            }
            default -> { question = a + " × " + b; answer = a * b; }
        }
        Challenge c = new Challenge(UUID.randomUUID(), userId, skinId, question, answer);
        pending.put(c.id(), c);
        return c;
    }

    /**
     * Vérifie la réponse. Le calcul est supprimé dans tous les cas :
     * il ne peut servir qu'une seule fois, même après une mauvaise réponse.
     */
    public Result check(UUID challengeId, UUID userId, UUID skinId, int answer) {
        Challenge c = pending.remove(challengeId);
        if (c == null || !c.userId().equals(userId) || !c.skinId().equals(skinId)) {
            return Result.UNKNOWN;
        }
        return c.answer() == answer ? Result.CORRECT : Result.WRONG;
    }
}
