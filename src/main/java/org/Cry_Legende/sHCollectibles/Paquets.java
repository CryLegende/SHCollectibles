package org.Cry_Legende.sHCollectibles;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Entités que seuls les clients connaissent. L'entité est créée par le serveur ({@code World#createEntity}) mais jamais
 * ajoutée au monde : on la règle avec l'API Bukkit comme une vraie, puis on l'envoie par paquets construits avec les
 * données du serveur lui-même (mêmes valeurs que ce que le suivi des entités enverrait). Le serveur n'a rien à faire
 * vivre, suivre ni sauvegarder, et rien ne reste s'il s'arrête.
 * <p>
 * Les classes du serveur (noms Mojang, Paper 26.3) sont lues par réflexion au démarrage : si l'une manque,
 * {@link #charger} rend null et les effets reprennent de vraies entités.
 */
final class Paquets {

    private final Method handle;
    private final Method id;
    private final Method uuid;
    private final Method type;
    private final Method data;
    private final Method packDirty;
    private final Method nonDefault;
    private final Constructor<?> add;
    private final Constructor<?> setData;
    private final Constructor<?> bundle;
    private final Constructor<?> remove;
    private final Object zero;
    private final Field connection;
    private final Method send;

    private Paquets() throws ReflectiveOperationException {
        Class<?> craftEntity = Class.forName("org.bukkit.craftbukkit.entity.CraftEntity");
        Class<?> nmsEntity = Class.forName("net.minecraft.world.entity.Entity");
        Class<?> entityData = Class.forName("net.minecraft.network.syncher.SynchedEntityData");
        Class<?> entityType = Class.forName("net.minecraft.world.entity.EntityType");
        Class<?> vec3 = Class.forName("net.minecraft.world.phys.Vec3");
        String game = "net.minecraft.network.protocol.game.";
        handle = craftEntity.getMethod("getHandle");
        id = nmsEntity.getMethod("getId");
        uuid = nmsEntity.getMethod("getUUID");
        type = nmsEntity.getMethod("getType");
        data = nmsEntity.getMethod("getEntityData");
        packDirty = entityData.getMethod("packDirty");
        nonDefault = entityData.getMethod("getNonDefaultValues");
        add = Class.forName(game + "ClientboundAddEntityPacket").getConstructor(int.class, UUID.class, double.class,
                double.class, double.class, float.class, float.class, entityType, int.class, vec3, double.class);
        setData = Class.forName(game + "ClientboundSetEntityDataPacket").getConstructor(int.class, List.class);
        bundle = Class.forName(game + "ClientboundBundlePacket").getConstructor(Iterable.class);
        remove = Class.forName(game + "ClientboundRemoveEntitiesPacket").getConstructor(int[].class);
        zero = vec3.getField("ZERO").get(null);
        connection = Class.forName("net.minecraft.server.level.ServerPlayer").getField("connection");
        send = connection.getType().getMethod("send", Class.forName("net.minecraft.network.protocol.Packet"));
    }

    /** Null si le serveur n'a pas les classes attendues (le message dit laquelle). */
    static Paquets charger(Logger log) {
        try {
            return new Paquets();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            log.warning("Effets par paquets indisponibles sur ce serveur (" + e + ") : les effets utilisent de vraies entités.");
            return null;
        }
    }

    /** Apparition : l'entité et toutes ses données dans un seul envoi (le client n'a aucune image sans elles). */
    Object apparition(Entity e) {
        try {
            Object nms = handle.invoke(e);
            Object d = data.invoke(nms);
            packDirty.invoke(d);
            Location at = e.getLocation();
            int n = (int) id.invoke(nms);
            Object addPacket = add.newInstance(n, uuid.invoke(nms), at.getX(), at.getY(), at.getZ(), at.getPitch(),
                    at.getYaw(), type.invoke(nms), 0, zero, (double) at.getYaw());
            Object values = nonDefault.invoke(d);
            if (values == null) {
                return addPacket;
            }
            return bundle.newInstance(List.of(addPacket, setData.newInstance(n, values)));
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Données changées depuis le dernier envoi, ou null s'il n'y en a pas. */
    Object changements(Entity e) {
        try {
            Object nms = handle.invoke(e);
            Object values = packDirty.invoke(data.invoke(nms));
            return values == null ? null : setData.newInstance((int) id.invoke(nms), values);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    Object disparition(int... ids) {
        try {
            return remove.newInstance((Object) ids);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    void envoie(Player p, Object paquet) {
        if (paquet == null || !p.isOnline()) {
            return;
        }
        try {
            Object c = connection.get(handle.invoke(p));
            if (c != null) {
                send.invoke(c, paquet);
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
