package fr.miage.skull.marketservice.config;

import fr.miage.skull.marketservice.model.Skin;
import fr.miage.skull.marketservice.repository.SkinRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;


@Component
public class SkinInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SkinInitializer.class);

    private final SkinRepository skins;

    public SkinInitializer(SkinRepository skins) {
        this.skins = skins;
    }

    @Override
    public void run(String... args) {
        // Le skin Classique est dispo, les autres sont à acheter
        creerSiAbsent("Classique", "Les tuiles d'origine du jeu",
                "img/skins/rose.png", "img/skins/skull.png", true);
        creerSiAbsent("Japon", "Fleur de cerisier et démon japonais",
                "img/skins/cerisier.png", "img/skins/demon-japonais.png", false);
        creerSiAbsent("Égypte", "Lotus et amphore",
                "img/skins/lotus.png", "img/skins/amphora.png", false);
        creerSiAbsent("Pirate", "Trésor et drapeau pirate",
                "img/skins/tresor.png", "img/skins/drapeau-pirate.png", false);
        creerSiAbsent("Halloween", "Citrouille et vampire",
                "img/skins/citrouille.png", "img/skins/vampire.png", false);
        creerSiAbsent("Noël", "Sapin et père Noël",
                "img/skins/sapin.png", "img/skins/pere-noel.png", false);
    }


    private void creerSiAbsent(String nom, String description,
                               String imageFleur, String imageCrane, boolean debloquee) {
        if (skins.existsByName(nom)) {
            return;
        }
        Skin s = new Skin();
        s.setName(nom);
        s.setDescription(description);
        s.setFlowerImage(imageFleur);
        s.setSkullImage(imageCrane);
        s.setUnlocked(debloquee);
        skins.save(s);
        log.info("Apparence créée : {}", nom);
    }
}
