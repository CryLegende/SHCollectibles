package org.Cry_Legende.sHCollectibles;

import org.Cry_Legende.socle.PontServeur;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.logging.Logger;

/**
 * Entités que seuls les clients connaissent. L'entité est créée par le serveur ({@code World#createEntity}) mais jamais
 * ajoutée au monde : on la règle avec l'API Bukkit comme une vraie, puis on l'envoie par paquets construits avec les
 * données du serveur lui-même (voir {@link PontServeur}). Le serveur n'a rien à faire vivre, suivre ni sauvegarder, et rien ne
 * reste s'il s'arrête. Si un rouage manque, {@link #charger} rend null et les effets reprennent de vraies entités.
 */
final class Paquets {

    private final PontServeur serveur;

    private Paquets(PontServeur serveur) {
        this.serveur = serveur;
    }

    /** Null si le serveur n'a pas les classes attendues (le message dit laquelle). */
    static Paquets charger(Logger log) {
        try {
            return new Paquets(PontServeur.creer());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            log.warning("Effets par paquets indisponibles sur ce serveur (" + e + ") : les effets utilisent de vraies entités.");
            return null;
        }
    }

    /** Apparition : l'entité et toutes ses données dans un seul envoi (le client n'a aucune image sans elles). */
    Object apparition(Entity e) {
        Object nms = serveur.handle(e);
        serveur.changements(nms); // ce qui part maintenant ne repartira pas comme un changement
        Location at = e.getLocation();
        int n = e.getEntityId();
        Object ajout = serveur.apparition(serveur.type(nms), n, e.getUniqueId(), at.getX(), at.getY(), at.getZ(), at.getPitch(), at.getYaw(), 0, at.getYaw());
        Object donnees = serveur.donnees(n, serveur.valeurs(nms));
        return donnees == null ? ajout : serveur.lot(List.of(ajout, donnees));
    }

    /** Données changées depuis le dernier envoi, ou null s'il n'y en a pas. */
    Object changements(Entity e) {
        return serveur.donnees(e.getEntityId(), serveur.changements(serveur.handle(e)));
    }

    Object disparition(int... ids) {
        return serveur.retrait(ids);
    }

    void envoie(Player p, Object paquet) {
        serveur.envoyer(p, paquet);
    }
}
