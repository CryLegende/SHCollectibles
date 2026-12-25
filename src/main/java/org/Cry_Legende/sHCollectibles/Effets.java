package org.Cry_Legende.sHCollectibles;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.Cry_Legende.socle.Variables;
import org.bukkit.Bukkit;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Firework;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Joue les actions d'une trouvaille. Les effets ne sont montrés qu'au joueur. L'hologramme et les objets n'existent que
 * chez lui : envoyés par paquets ({@link Paquets}), le serveur n'a aucune entité à faire vivre ; de vraies entités
 * (jamais sauvegardées) seulement si le serveur n'a pas les classes attendues, et pour le feu d'artifice.
 */
final class Effets implements Listener {

    /** Laisse au client le temps de voir l'objet avant de l'animer. */
    private static final int FIRST = 2;

    private final SHCollectibles plugin;
    private final Set<Entity> shown = ConcurrentHashMap.newKeySet();
    /** Envoi par paquets ; null sans lui (classes du serveur introuvables, ou envoi en échec) : de vraies entités. */
    private volatile Paquets paquets;
    /** Entités envoyées par paquets et pas encore retirées : numéro → joueur qui les voit. */
    private final Map<Integer, UUID> envoyees = new ConcurrentHashMap<>();

    Effets(SHCollectibles plugin) {
        this.plugin = plugin;
        this.paquets = Paquets.charger(plugin.getLogger());
    }

    /**
     * @param item collectible où jouer les effets ; null : textes, son et commandes seulement
     * @param more lignes du plugin à la suite de celles de la collection, avant les lignes vides qui les ferment
     */
    void play(Player p, Collection c, Collection.Item item, Actions a, int found, List<String> more) {
        String[] r = {"joueur", p.getName(), "trouves", Integer.toString(found), "total", Integer.toString(c.total()),
                "restants", Integer.toString(Math.max(0, c.total() - found))};
        List<String> chat = a.chat();
        int end = chat.size();
        while (end > 0 && chat.get(end - 1).isBlank()) {
            end--;
        }
        chat.subList(0, end).forEach(line -> p.sendMessage(Textes.forPlayer(p, line, r)));
        more.stream().filter(line -> !line.isBlank()).forEach(line -> p.sendMessage(Textes.component(line)));
        chat.subList(end, chat.size()).forEach(line -> p.sendMessage(Textes.forPlayer(p, line, r)));
        if (!a.title().isEmpty() || !a.subtitle().isEmpty()) {
            p.showTitle(Title.title(Textes.forPlayer(p, a.title(), r), Textes.forPlayer(p, a.subtitle(), r),
                    Title.Times.times(ticks(a.fadeIn()), ticks(a.stay()), ticks(a.fadeOut()))));
        }
        sound(p, a.sound(), p.getLocation());
        for (String raw : a.commands()) {
            String command = Variables.remplacer(p, Textes.replace(raw, r));
            try {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            } catch (RuntimeException e) {
                // La trouvaille est déjà comptée : une commande en échec ne doit pas priver le joueur des suivantes
                plugin.getLogger().warning("Collection " + c.id() + ", récompense en échec « " + command + " » : " + e.getMessage());
            }
        }
        Location at = item == null ? null : item.center().location();
        if (at == null) {
            return;
        }
        at.setY(item.place().y());
        if (a.hologram() != null) {
            hologram(p, at, a.hologram(), r);
        }
        if (a.items() != null) {
            items(p, at, a.items());
        }
        if (a.firework() != null) {
            firework(p, at, a.firework());
        }
    }

    static void sound(Player p, Actions.Son s, Location at) {
        if (!s.key().isEmpty()) {
            p.playSound(at, s.key(), SoundCategory.MASTER, s.volume(), s.pitch());
        }
    }

    private void hologram(Player p, Location at, Actions.Hologram h, String[] r) {
        Component text = Component.empty();
        for (int i = 0; i < h.lines().size(); i++) {
            text = text.append(i == 0 ? Component.empty() : Component.newline()).append(Textes.forPlayer(p, h.lines().get(i), r));
        }
        Component all = text;
        TextDisplay e = create(at.clone().add(0, h.height(), 0), TextDisplay.class, d -> {
            d.setBillboard(Display.Billboard.CENTER);
            d.setShadowed(true);
            d.setBrightness(new Display.Brightness(15, 15));
            d.text(all);
        });
        show(p, e, h.ticks());
    }

    /** Les objets montent puis retombent autour du collectible, animés par le client. */
    private void items(Player p, Location at, Actions.Items it) {
        int[] left = {it.count()};
        BukkitTask[] task = new BukkitTask[1];
        task[0] = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (left[0]-- <= 0 || !p.isOnline() || p.getWorld() != at.getWorld()) {
                task[0].cancel();
                return;
            }
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            Material m = it.materials().get(rnd.nextInt(it.materials().size()));
            double angle = rnd.nextDouble(Math.PI * 2);
            float far = it.spread() * (0.4f + rnd.nextFloat() * 0.6f);
            Vector3f end = new Vector3f((float) Math.cos(angle) * far, -0.4f, (float) Math.sin(angle) * far);
            Vector3f top = new Vector3f(end.x * 0.55f, it.top() * (0.55f + rnd.nextFloat() * 0.45f), end.z * 0.55f);
            Quaternionf turn = new Quaternionf().rotateY((float) angle);
            ItemDisplay e = create(at.clone().add(0, it.height(), 0), ItemDisplay.class, d -> {
                d.setItemStack(new ItemStack(m));
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GROUND);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setTransformation(transformation(new Vector3f(), turn, it.size()));
            });
            show(p, e, FIRST + it.rise() + it.fall());
            // une courbe de lancer en trois droites : il monte vite, plane un instant au sommet, puis tombe
            int up = Math.max(1, Math.round(it.rise() * 0.7f)), over = Math.max(1, it.rise() - up + Math.round(it.fall() * 0.35f));
            int down = Math.max(1, it.rise() + it.fall() - up - over);
            Vector3f rising = new Vector3f(top.x * 0.7f, top.y * 0.91f, top.z * 0.7f);
            Vector3f falling = new Vector3f(top).lerp(end, 0.35f).setComponent(1, top.y - 0.1225f * (top.y - end.y));
            glide(p, e, rising, turn, it.size() * 1.7f, up, FIRST);
            glide(p, e, falling, turn, it.size() * 1.65f, over, FIRST + up);
            glide(p, e, end, turn, it.size(), down, FIRST + up + over);
            sound(p, it.sound(), at);
        }, 0L, it.delay());
    }

    private void glide(Player p, ItemDisplay e, Vector3f to, Quaternionf turn, float size, int duration, long after) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (paquets == null ? !e.isValid() : !envoyees.containsKey(e.getEntityId())) {
                return;
            }
            e.setInterpolationDelay(0);
            e.setInterpolationDuration(duration);
            e.setTransformation(transformation(to, turn, size));
            envoyer(p, pq -> pq.changements(e));
        }, after);
    }

    private static Transformation transformation(Vector3f move, Quaternionf turn, float size) {
        return new Transformation(move, turn, new Vector3f(size, size, size), new Quaternionf());
    }

    private void firework(Player p, Location at, Actions.Firework f) {
        Firework e = at.getWorld().spawn(at.clone().add(0, f.height(), 0), Firework.class, d -> {
            d.setPersistent(false);
            d.setVisibleByDefault(false);
            d.setSilent(true);
            FireworkMeta meta = d.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder().with(f.type()).withColor(f.colors()).withFade(f.fade()).build());
            d.setFireworkMeta(meta);
        });
        shown.add(e);
        p.showEntity(plugin, e);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (e.isValid()) {
                e.detonate();
            }
            Bukkit.getScheduler().runTaskLater(plugin, () -> shown.remove(e), 20L);
        }, 2L);
    }

    /** Un feu d'artifice montré à un seul joueur ne blesse personne. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (shown.contains(e.getDamager())) {
            e.setCancelled(true);
        }
    }

    /** Entité d'un effet, réglée par {@code setup} : créée sans être ajoutée au monde, ou vraie entité invisible aux autres. */
    private <T extends Entity> T create(Location at, Class<T> type, Consumer<T> setup) {
        if (paquets == null) {
            return at.getWorld().spawn(at, type, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                setup.accept(d);
            });
        }
        T e = at.getWorld().createEntity(at, type);
        setup.accept(e);
        return e;
    }

    private void show(Player p, Entity e, long ticks) {
        if (paquets == null) {
            shown.add(e);
            p.showEntity(plugin, e);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                shown.remove(e);
                e.remove();
            }, ticks);
            return;
        }
        int id = e.getEntityId();
        envoyees.put(id, p.getUniqueId());
        envoyer(p, pq -> pq.apparition(e));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (envoyees.remove(id) != null) {
                envoyer(p, pq -> pq.disparition(id));
            }
        }, ticks);
    }

    /**
     * Envoie le paquet que fabrique {@code paquet}. À la première erreur (serveur mis à jour dont les classes ont changé),
     * une ligne dans la console et l'envoi par paquets s'arrête : les effets suivants prennent de vraies entités.
     */
    private void envoyer(Player p, java.util.function.Function<Paquets, Object> paquet) {
        Paquets pq = paquets;
        if (pq == null) {
            return;
        }
        try {
            pq.envoie(p, paquet.apply(pq));
        } catch (RuntimeException | LinkageError ex) {
            if (paquets != null) {
                paquets = null;
                plugin.getLogger().warning("Effets par paquets indisponibles sur ce serveur (" + ex + ") : les effets utilisent de vraies entités.");
            }
        }
    }

    void clear() {
        for (Entity e : List.copyOf(shown)) {
            e.remove();
        }
        shown.clear();
        if (paquets != null) {
            for (Map.Entry<Integer, UUID> e : Map.copyOf(envoyees).entrySet()) {
                Player p = Bukkit.getPlayer(e.getValue());
                if (p != null) {
                    envoyer(p, pq -> pq.disparition(e.getKey()));
                }
            }
        }
        envoyees.clear();
    }

    private static Duration ticks(int n) {
        return Duration.ofMillis(Math.max(0, n) * 50L);
    }
}
