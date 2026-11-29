package org.Cry_Legende.sHCollectibles;

import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/**
 * Textes de messages.yml. Le fichier du jar sert de valeurs par défaut : une clé absente du fichier du serveur garde le
 * texte du jar, une valeur vide posée exprès reste muette.
 */
final class Textes {

    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('&').hexCharacter('#').hexColors().build();

    private final YamlConfiguration file;

    Textes(YamlConfiguration file) {
        this.file = file;
    }

    /** Envoie chat.« key » ; un message vide n'est pas envoyé. */
    void send(CommandSender to, String key, String... replacements) {
        String text = text("chat." + key, replacements);
        if (!text.isEmpty()) {
            to.sendMessage(component(text));
        }
    }

    String text(String key, String... replacements) {
        return replace(file.getString(key), replacements);
    }

    /** Place dans un classement : 1er, puis 2e, 3e... */
    static String rang(int place) {
        return place == 1 ? "1er" : place + "e";
    }

    static String replace(String text, String... replacements) {
        if (text == null) {
            return "";
        }
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            text = text.replace("{" + replacements[i] + "}", replacements[i + 1]);
        }
        return text;
    }

    /** Texte d'une collection pour un joueur : placeholders lus, couleurs & ou § acceptées. */
    static Component forPlayer(Player p, String text, String... replacements) {
        return component(PlaceholderAPI.setPlaceholders(p, replace(text, replacements)).replace('§', '&'));
    }

    static Component component(String text) {
        return LEGACY.deserialize(text);
    }
}
