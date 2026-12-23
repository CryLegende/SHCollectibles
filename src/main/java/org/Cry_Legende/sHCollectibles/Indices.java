package org.Cry_Legende.sHCollectibles;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Où se cachent les têtes qui restent (section « indices ») : après une trouvaille, le joueur lit le nom de quelques lieux.
 * Un lieu est une zone de zones.yml ; son nom, et si le joueur l'a déjà découvert, sont lus par PlaceholderAPI. « letters » :
 * lettres au plus pour les noms d'une ligne ; « reach » : blocs au plus entre une tête hors zone et la zone qui la désigne ; « except » : zones
 * dont on ne dit rien.
 */
record Indices(boolean enabled, int most, int letters, double reach, Set<String> except, String name, String known) {

    /** Zones des têtes qui restent, la plus proche d'abord ; « outside » : il en reste aussi hors de toute zone. */
    record Places(List<String> zones, boolean outside) {
        static final Places NONE = new Places(List.of(), false);
    }

    private static final Pattern COLORS = Pattern.compile("(?i)[&§](?:#[0-9a-f]{6}|[0-9a-fk-orx])");

    /** Sans section : aucun indice. */
    static Indices read(ConfigurationSection s) {
        if (s == null) {
            return new Indices(false, 0, 0, 0, Set.of(), "", "");
        }
        return new Indices(s.getBoolean("actif", true), Math.max(1, s.getInt("lieux-max", 3)), Math.max(1, s.getInt("lettres-max", 42)),
                Math.max(0, s.getDouble("pres-de", 4)), Set.copyOf(s.getStringList("sauf")), s.getString("nom", "{zone}"),
                s.getString("decouvert", ""));
    }

    /**
     * Les lieux où il reste des têtes de la collection, du plus proche de « from » au plus éloigné. Aucun quand la collection n'a
     * pas une tête dans une zone dont on parle : ses lieux ne sont pas de ceux que le joueur connaît.
     */
    Places places(Collection c, Set<Integer> found, Zones zones, Lieu from) {
        if (!enabled) {
            return Places.NONE;
        }
        Map<String, Double> nearest = new LinkedHashMap<>();
        boolean outside = false;
        boolean placed = false;
        for (Collection.Item i : c.items().values()) {
            String zone = zones.near(i, reach);
            if (zone != null && except.contains(zone)) {
                zone = null;
            }
            placed |= zone != null;
            if (found.contains(i.id())) {
                continue;
            }
            if (zone == null) {
                outside = true;
            } else {
                double d = from.world().equals(i.place().world()) ? from.distance(i.place()) : Double.MAX_VALUE;
                nearest.merge(zone, d, Math::min);
            }
        }
        if (!placed) {
            return Places.NONE;
        }
        List<String> order = nearest.entrySet().stream().sorted(Map.Entry.comparingByValue()).map(Map.Entry::getKey).toList();
        return new Places(order, outside);
    }

    /**
     * Ces lieux, écrits pour le joueur dont « reader » lit les placeholders ; vide quand il n'y a rien à dire. Un lieu qu'il n'a
     * pas découvert n'est pas nommé. Un lieu de trop, ou dont le nom ne se lit pas, devient « ailleurs ».
     */
    String write(Places p, UnaryOperator<String> reader, Textes m) {
        List<String> parts = new ArrayList<>();
        int hidden = 0;
        int used = 0;
        boolean elsewhere = p.outside();
        for (String zone : p.zones()) {
            String answer = known.isEmpty() ? "true" : reader.apply(known.replace("{zone}", zone)).trim();
            if (answer.equalsIgnoreCase("false")) {
                hidden++;
                continue;
            }
            String label = COLORS.matcher(reader.apply(name.replace("{zone}", zone))).replaceAll("").trim();
            boolean read = answer.equalsIgnoreCase("true") && !label.isEmpty() && !label.contains("%");
            if (read && fits(parts, used, label)) {
                parts.add(label);
                used += label.length();
            } else {
                elsewhere = true;
            }
        }
        if (hidden > 0) {
            String label = m.text(hidden == 1 ? "indices.inconnu" : "indices.inconnus", "n", Integer.toString(hidden));
            if (fits(parts, used, label)) {
                parts.add(label);
            } else {
                elsewhere = true;
            }
        }
        if (parts.isEmpty()) {
            return p.zones().isEmpty() && p.outside() ? m.text("indices.dehors") : "";
        }
        if (elsewhere) {
            parts.add(m.text("indices.ailleurs"));
        }
        int last = parts.size() - 1;
        return last == 0 ? parts.get(0) : String.join(m.text("indices.separateur"), parts.subList(0, last)) + m.text("indices.dernier") + parts.get(last);
    }

    private boolean fits(List<String> parts, int used, String label) {
        return parts.isEmpty() || parts.size() < most && used + label.length() <= letters;
    }
}
