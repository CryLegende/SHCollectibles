package org.Cry_Legende.sHCollectibles;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/** Clic droit sur un collectible, et protection des têtes. */
final class Recherche implements Listener {

    /** Collectible et sa collection. */
    record Found(Collection collection, Collection.Item item) {
    }

    private final SHCollectibles plugin;
    private final Effets effets;
    /** Collectibles par monde, puis par case. */
    private volatile Map<String, Map<Long, Found>> places = Map.of();
    private final Set<String> writing = ConcurrentHashMap.newKeySet();
    private final APayer unpaid = new APayer();

    Recherche(SHCollectibles plugin, Effets effets) {
        this.plugin = plugin;
        this.effets = effets;
    }

    /** Refait l'index des cases à partir des réglages. */
    void index(Reglages settings) {
        Map<String, Map<Long, Found>> out = new HashMap<>();
        for (Collection c : settings.collections().values()) {
            for (Collection.Item item : c.items().values()) {
                Lieu l = item.place();
                out.computeIfAbsent(l.world(), k -> new HashMap<>())
                        .put(cle((int) Math.floor(l.x()), (int) Math.floor(l.y()), (int) Math.floor(l.z())), new Found(c, item));
            }
        }
        places = out;
    }

    Found at(Block b) {
        Map<Long, Found> world = places.get(b.getWorld().getName());
        return world == null ? null : world.get(cle(b.getX(), b.getY(), b.getZ()));
    }

    /** Clé d'un bloc dans la table des têtes : x et z sur 27 bits, y au-dessus. */
    private static long cle(int x, int y, int z) {
        return ((long) x & 0x7FFFFFF) | (((long) z & 0x7FFFFFF) << 27) | ((long) y << 54);
    }

    /** Un événement annulé compte aussi : les têtes sont dans des régions où l'interaction est refusée. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || e.getClickedBlock() == null) {
            return;
        }
        Found f = at(e.getClickedBlock());
        if (f == null) {
            return;
        }
        Player p = e.getPlayer();
        Textes m = plugin.messages();
        Collection c = f.collection();
        Donnees d = plugin.joueurs().get(p.getUniqueId());
        if (!c.enabled()) {
            m.send(p, "fermee", "nom", c.coloredName());
        } else if (plugin.settings().refusedModes().contains(p.getGameMode())) {
            m.send(p, "mode-refuse");
        } else if (!allowed(p, c)) {
            m.send(p, "anciennete", "nom", c.coloredName());
        } else if (d == null) {
            m.send(p, "chargement");
        } else if (d.completed().contains(c.id())) {
            m.send(p, "deja-complete", "nom", c.coloredName());
        } else if (d.read(c.id()).contains(f.item().id())) {
            m.send(p, "deja-trouve", "nom", c.coloredName());
        } else {
            take(p, c, f.item());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Found f = at(e.getBlock());
        if (f != null) {
            e.setCancelled(true);
            boolean admin = e.getPlayer().hasPermission("shcollectibles.admin.remove");
            plugin.messages().send(e.getPlayer(), admin ? "protege-admin" : "protege", "collection", f.collection().id(),
                    "numero", Integer.toString(f.item().id()));
        }
    }

    static boolean allowed(Player p, Collection c) {
        return c.permission().isEmpty() || p.isOp() || p.hasPermission(c.permission());
    }

    /** Enregistre la trouvaille, puis donne la récompense seulement si la base ne l'avait pas déjà. */
    void take(Player p, Collection c, Collection.Item item) {
        UUID id = p.getUniqueId();
        String name = p.getName();
        String key = id + "/" + c.id() + "/" + item.id();
        if (!writing.add(key)) {
            return;
        }
        plugin.joueurs().io("Trouvaille de " + name + " (" + c.id() + " " + item.id() + ")", () -> {
            boolean added = false;
            boolean saved = false;
            try {
                added = plugin.store().add(id, c.id(), item.id());
                saved = true;
                if (added) {
                    unpaid.add(key, () -> plugin.store().remove(id, c.id(), item.id()));
                }
            } finally {
                boolean isNew = added;
                boolean isSaved = saved;
                plugin.sync(() -> {
                    writing.remove(key);
                    unpaid.done(key);
                    // Le joueur du moment : il s'est peut-être reconnecté pendant l'écriture
                    Player now = Bukkit.getPlayer(id);
                    if (isSaved) {
                        taken(id, name, now, c, item, isNew);
                    } else if (now != null) {
                        plugin.messages().send(now, "erreur");
                    }
                });
            }
        });
    }

    /** Arrêt du plugin, base encore ouverte : les trouvailles et les fins pas encore récompensées sont rendues, elles se referont. */
    void giveBack() {
        unpaid.giveBack((key, e) -> plugin.getLogger().log(Level.WARNING, "Trouvaille gardée sans sa récompense : " + key, e));
    }

    private void taken(UUID id, String name, Player p, Collection c, Collection.Item item, boolean isNew) {
        Donnees d = plugin.joueurs().get(id);
        if (p == null || d == null) {
            if (isNew) {
                // Parti avant la récompense : la trouvaille est rendue, il pourra la refaire
                plugin.joueurs().io("Trouvaille rendue à " + name, () -> plugin.store().remove(id, c.id(), item.id()));
            }
            return;
        }
        d.finds(c.id()).add(item.id());
        if (!isNew) {
            plugin.messages().send(p, "deja-trouve", "nom", c.coloredName());
            return;
        }
        // add : la fin d'une collection n'est donnée qu'une fois, même si elle vient de l'être par finsDues
        boolean last = c.hasAll(d.read(c.id())) && d.completed().add(c.id());
        if (last) {
            plugin.joueurs().addCompletion(c.id());
            plugin.joueurs().io("Collection complète de " + name, () -> {
                plugin.store().complete(id, c.id());
                rang(p, c);
            });
        }
        effets.play(p, c, item, last ? c.complete() : c.actionsFor(item), c.shown(d.read(c.id()), last), last ? List.of() : lieux(p, c, item, d));
        plugin.detecteur().onFind(p);
    }

    /** Les deux lignes qui disent où se cachent les têtes qui restent ; aucune quand il n'y a rien d'utile à en dire. */
    private List<String> lieux(Player p, Collection c, Collection.Item item, Donnees d) {
        Reglages s = plugin.settings();
        Textes m = plugin.messages();
        Set<Integer> found = d.read(c.id());
        String text = s.indices().write(s.indices().places(c, found, s.zones(), item.place()), line -> PlaceholderAPI.setPlaceholders(p, line), m);
        if (text.isEmpty()) {
            return List.of();
        }
        long left = c.items().keySet().stream().filter(n -> !found.contains(n)).count();
        return List.of(m.text("indices.titre", "restants", Long.toString(left)), m.text("indices.ligne", "lieux", text));
    }

    /** Combien l'ont finie, lui compris : lu en base juste après l'écriture, dit au joueur sur le fil principal. */
    private void rang(Player p, Collection c) throws SQLException {
        int rank = plugin.store().completionCount(c.id());
        plugin.sync(() -> {
            if (p.isOnline() && rank > 0) {
                plugin.messages().send(p, "rang-completion", "couleur", c.color(), "rang", Textes.rang(rank), "nom", c.coloredName());
            }
        });
    }

    /** Donne à un joueur les fins de collection qui lui reviennent depuis qu'une tête a été retirée ({@link Collection#due}). */
    void finsDues(Player p) {
        Donnees d = plugin.joueurs().get(p.getUniqueId());
        if (d == null) {
            return;
        }
        for (Collection c : plugin.settings().collections().values()) {
            if (c.due(d) && allowed(p, c) && d.completed().add(c.id())) {
                finDue(p, c, d);
            }
        }
    }

    /** Écrite en base d'abord : la récompense part seulement si elle n'y était pas déjà. */
    private void finDue(Player p, Collection c, Donnees d) {
        UUID id = p.getUniqueId();
        String name = p.getName();
        String key = id + "/" + c.id();
        plugin.joueurs().io("Fin de collection due à " + name + " (" + c.id() + ")", () -> {
            boolean isNew;
            try {
                isNew = plugin.store().complete(id, c.id());
            } catch (SQLException e) {
                d.completed().remove(c.id()); // redonnée à la prochaine connexion
                throw e;
            }
            if (!isNew) {
                return;
            }
            unpaid.add(key, () -> plugin.store().uncomplete(id, c.id()));
            plugin.sync(() -> {
                unpaid.done(key);
                // Le joueur du moment : il s'est peut-être reconnecté pendant l'écriture
                Player now = Bukkit.getPlayer(id);
                Donnees current = plugin.joueurs().get(id);
                if (now == null || current == null) {
                    // Parti avant la récompense : il l'aura à sa prochaine connexion
                    plugin.joueurs().io("Fin de collection rendue à " + name, () -> plugin.store().uncomplete(id, c.id()));
                    return;
                }
                current.completed().add(c.id());
                plugin.joueurs().addCompletion(c.id());
                plugin.getLogger().info(name + " : fin de la collection " + c.id() + " donnée, une tête retirée lui manquait.");
                plugin.messages().send(now, "fin-due", "couleur", c.color(), "nom", c.coloredName());
                effets.play(now, c, null, c.complete(), c.total(), List.of());
                plugin.joueurs().io("Rang de " + name, () -> rang(now, c));
            });
        });
    }
}
