package fr.miage.skull.marketservice;

import fr.miage.skull.marketservice.config.SkinInitializer;
import fr.miage.skull.marketservice.model.Skin;
import fr.miage.skull.marketservice.repository.SkinRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SkinInitializerTests {

    @Mock SkinRepository skins;

    @InjectMocks SkinInitializer initializer;

    private List<Skin> apparencesCreees() {
        ArgumentCaptor<Skin> enregistrees = ArgumentCaptor.forClass(Skin.class);
        verify(skins, atLeastOnce()).save(enregistrees.capture());
        return enregistrees.getAllValues();
    }

    @Test
    void auPremierDemarrageLesSixApparencesSontCreees() {
        when(skins.existsByName(anyString())).thenReturn(false);

        initializer.run();

        List<String> noms = apparencesCreees().stream().map(Skin::getName).toList();
        assertEquals(List.of("Classique", "Japon", "Égypte", "Pirate", "Halloween", "Noël"), noms);
    }

    @Test
    void auRedemarrageAucuneApparenceNEstRecreee() {
        when(skins.existsByName(anyString())).thenReturn(true);

        initializer.run();

        verify(skins, never()).save(any());
    }

    @Test
    void seuleUneApparenceManquanteEstRecreee() {
        when(skins.existsByName(anyString())).thenReturn(true);
        when(skins.existsByName("Pirate")).thenReturn(false);

        initializer.run();

        List<Skin> creees = apparencesCreees();
        assertEquals(1, creees.size());
        assertEquals("Pirate", creees.get(0).getName());
    }

    @Test
    void seuleClassiqueEstDebloqueeAuDepart() {
        when(skins.existsByName(anyString())).thenReturn(false);

        initializer.run();

        for (Skin s : apparencesCreees()) {
            assertEquals(s.getName().equals("Classique"), s.isUnlocked(), s.getName());
        }
    }

    @Test
    void chaqueApparenceAUneImageFleurEtUneImageCrane() {
        when(skins.existsByName(anyString())).thenReturn(false);

        initializer.run();

        for (Skin s : apparencesCreees()) {
            assertTrue(s.getFlowerImage().startsWith("img/skins/"), s.getName());
            assertTrue(s.getSkullImage().startsWith("img/skins/"), s.getName());
            assertNotEquals(s.getFlowerImage(), s.getSkullImage(), s.getName());
        }
    }
}
