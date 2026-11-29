package org.Cry_Legende.sHCollectibles;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** « 1er », puis « 2e », « 3e »... et la phrase de rang d'une collection complète. */
class RangTest {

    @Test
    void firstIsPremierThenNumbersWithE() {
        assertEquals("1er", Textes.rang(1));
        assertEquals("2e", Textes.rang(2));
        assertEquals("12e", Textes.rang(12));
        assertEquals("101e", Textes.rang(101));
    }

    @Test
    void sentenceTakesTheCollectionColor() {
        String text = Textes.replace("&7Vous êtes le {couleur}{rang} &7joueur à la finir.", "couleur", "&#FF9A2B", "rang", Textes.rang(12));
        assertEquals("&7Vous êtes le &#FF9A2B12e &7joueur à la finir.", text);
    }
}
