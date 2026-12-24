package org.Cry_Legende.sHCollectibles;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Ce qui est écrit en base mais pas encore récompensé (trouvailles, fins de collection), et comment le rendre. La récompense part
 * au tick suivant : si le serveur s'arrête entre les deux, elle ne viendrait jamais et le joueur ne pourrait pas refaire sa trouvaille.
 */
final class APayer {

    private final Map<String, Joueurs.IoTask> undo = new ConcurrentHashMap<>();

    void add(String key, Joueurs.IoTask giveBack) {
        undo.put(key, giveBack);
    }

    /** La récompense part maintenant, ou la trouvaille vient d'être rendue autrement. */
    void done(String key) {
        undo.remove(key);
    }

    /** Arrêt du plugin, base encore ouverte : tout ce qui reste est rendu. */
    void giveBack(BiConsumer<String, Exception> failed) {
        undo.forEach((key, task) -> {
            try {
                task.run();
            } catch (Exception e) {
                failed.accept(key, e);
            }
        });
        undo.clear();
    }
}
