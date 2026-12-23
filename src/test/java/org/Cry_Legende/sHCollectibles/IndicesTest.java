package org.Cry_Legende.sHCollectibles;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Où se cachent les têtes qui restent : les zones, l'ordre, et ce que le joueur en lit. */
class IndicesTest {

    private static final Textes TEXTES = new Textes(YamlConfiguration.loadConfiguration(new InputStreamReader(
            IndicesTest.class.getResourceAsStream("/messages.yml"), StandardCharsets.UTF_8)));

    private static YamlConfiguration yaml(String text) {
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(text);
        } catch (InvalidConfigurationException e) {
            throw new IllegalArgumentException(e);
        }
        return y;
    }

    /** La section livrée dans le jar. */
    private static Indices jar() {
        return Indices.read(YamlConfiguration.loadConfiguration(new InputStreamReader(
                IndicesTest.class.getResourceAsStream("/config.yml"), StandardCharsets.UTF_8)).getConfigurationSection("indices"));
    }

    private static final Collection TETES = Collection.read("Tetes", yaml("""
            collectibles:
              1:
                lieu: "spawn 5 64 5"
              2:
                lieu: "spawn 105 64 5"
              3:
                lieu: "spawn 55 64 5"
              4:
                lieu: "spawn 214 64 5"
              5:
                lieu: "spawn 500 64 5"
              6:
                lieu: "spawn 7 64 7"
              7:
                lieu: "ailleurs 5 64 5"
                zone: arene
            """), "");
    private static final Zones ZONES = Zones.read(yaml("""
            zones:
              usine:
                - "spawn 0 60 0 10 70 10"
              grotte:
                - "spawn 50 60 0 60 70 10"
              egout:
                - "spawn 100 60 0 110 70 10"
              rat:
                - "spawn 200 60 0 210 70 10"
            """), List.of(TETES));
    private static final Lieu ICI = TETES.items().get(1).place();

    private static final Map<String, String> NOMS = Map.of("usine", "&6Usine", "grotte", "§aGrotte souterraine", "egout", "&#11AAFFÉgouts",
            "rat", "&6Un rat !", "arene", "&6&lArène PvP");

    /** PlaceholderAPI pour un joueur qui a découvert ces lieux ; ce qu'il ne connaît pas reste tel quel. */
    private static UnaryOperator<String> joueur(String... decouverts) {
        return text -> {
            for (Map.Entry<String, String> en : NOMS.entrySet()) {
                text = text.replace("%shcodex_name_" + en.getKey() + "%", en.getValue())
                        .replace("%shcodex_is_discovered_" + en.getKey() + "%", String.valueOf(List.of(decouverts).contains(en.getKey())));
            }
            return text;
        };
    }

    private static String dit(Indices i, Set<Integer> trouvees, String... decouverts) {
        return i.write(i.places(TETES, trouvees, ZONES, ICI), joueur(decouverts), TEXTES);
    }

    /** Une tête à quatre blocs d'une zone est dite dans cette zone ; à cinq, elle est ailleurs. Une « zone » écrite l'emporte. */
    @Test
    void zoneLaPlusProche() {
        assertEquals("usine", ZONES.near(TETES.items().get(1), 4));
        assertEquals("rat", ZONES.near(TETES.items().get(4), 4));
        assertNull(ZONES.near(TETES.items().get(4), 3));
        assertNull(ZONES.near(TETES.items().get(5), 4));
        assertEquals("arene", ZONES.near(TETES.items().get(7), 0));
        assertEquals(1, ZONES.total("egout"), "le compte de la zone ne change pas");
        assertEquals(0, ZONES.total("rat"));
    }

    @Test
    void duPlusProcheAuPlusEloigne() {
        Indices.Places p = jar().places(TETES, Set.of(1), ZONES, ICI);
        assertEquals(List.of("usine", "grotte", "egout", "rat", "arene"), p.zones());
        assertTrue(p.outside());
        // tout trouvé dans un lieu : il n'est plus cité
        assertEquals(List.of("grotte", "egout", "rat"), jar().places(TETES, Set.of(1, 6, 7), ZONES, ICI).zones());
    }

    @Test
    void troisLieuxPuisAilleurs() {
        String tous = dit(jar(), Set.of(1), "usine", "grotte", "egout", "rat", "arene");
        assertEquals("Usine&7, &eGrotte souterraine&7, &eÉgouts &7et &eailleurs", tous);
        assertEquals("Égouts", dit(jar(), Set.of(1, 3, 4, 5, 6, 7), "egout"));
        assertEquals("Grotte souterraine &7et &eÉgouts", dit(jar(), Set.of(1, 4, 5, 6, 7), "egout", "grotte"));
    }

    /** Un lieu à découvrir n'est jamais nommé. */
    @Test
    void lieuxADecouvrir() {
        assertEquals("5 lieux à découvrir &7et &eailleurs", dit(jar(), Set.of(1)));
        assertEquals("un lieu à découvrir", dit(jar(), Set.of(1, 3, 4, 5, 6, 7)));
        String un = dit(jar(), Set.of(1, 5), "grotte");
        assertEquals("Grotte souterraine &7et &e4 lieux à découvrir", un);
        assertTrue(!un.contains("Usine") && !un.contains("rat"));
    }

    /** Des noms trop longs pour la ligne : le lieu de trop devient « ailleurs », le premier est toujours cité. */
    @Test
    void laLigneTientDansLeChat() {
        Indices court = new Indices(true, 3, 12, 4, Set.of(), "%shcodex_name_{zone}%", "");
        assertEquals("Usine&7, &eÉgouts &7et &eailleurs", dit(court, Set.of(1)));
        assertEquals("Grotte souterraine &7et &eailleurs", dit(court, Set.of(1, 6)));
    }

    @Test
    void rienAuxLieuxDuCodexNiSansReponse() {
        // il n'en reste que hors des lieux
        assertEquals("en dehors des lieux du codex", dit(jar(), Set.of(1, 2, 3, 4, 6, 7), "usine"));
        // aucune réponse au placeholder : le plugin du codex est absent, rien n'est dit
        Indices.Places p = jar().places(TETES, Set.of(1, 5), ZONES, ICI);
        assertEquals("", jar().write(p, text -> text, TEXTES));
        // aucune tête de la collection dans une zone, zones laissées de côté, indices éteints
        Zones aucune = Zones.read(yaml("zones: {}"), List.of());
        Collection fete = Collection.read("Fete", yaml("collectibles:\n  1:\n    lieu: \"fete 1 2 3\"\n  2:\n    lieu: \"fete 4 5 6\"\n"), "");
        assertEquals(Indices.Places.NONE, jar().places(fete, Set.of(1), aucune, fete.items().get(1).place()));
        Indices sauf = Indices.read(yaml("pres-de: 4\nsauf:\n  - usine\n  - grotte\n  - egout\n  - rat\n  - arene\n"));
        assertEquals(Indices.Places.NONE, sauf.places(TETES, Set.of(1), ZONES, ICI));
        // une seule zone laissée de côté : ses têtes sont ailleurs
        Indices.Places sansGrotte = Indices.read(yaml("pres-de: 4\nsauf:\n  - grotte\n")).places(TETES, Set.of(1, 5), ZONES, ICI);
        assertEquals(List.of("usine", "egout", "rat", "arene"), sansGrotte.zones());
        assertTrue(sansGrotte.outside());
        assertEquals(Indices.Places.NONE, Indices.read(null).places(TETES, Set.of(1), ZONES, ICI));
    }
}
