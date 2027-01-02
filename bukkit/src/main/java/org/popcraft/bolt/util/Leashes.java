package org.popcraft.bolt.util;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.LeashHitch;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.popcraft.bolt.BoltPlugin;
import org.popcraft.bolt.protection.EntityProtection;

import java.util.UUID;

public final class Leashes {
    private Leashes() {
    }

    public static void restoreProtection(final BoltPlugin plugin, final LeashHitch leash) {
        final PersistentDataContainer container = leash.getChunk().getPersistentDataContainer();
        final NamespacedKey key = key(plugin, leash);
        final String uuid = leash.getUniqueId().toString();
        final String previousUuid = container.get(key, PersistentDataType.STRING);
        if (uuid.equals(previousUuid) || (previousUuid != null && plugin.getServer().getEntity(UUID.fromString(previousUuid)) != null)) {
            return;
        }
        container.set(key, PersistentDataType.STRING, uuid);
        if (previousUuid == null) {
            return;
        }
        final EntityProtection previous = plugin.getBolt().getStore().loadEntityProtection(UUID.fromString(previousUuid)).join();
        if (previous == null) {
            return;
        }
        plugin.saveProtection(new EntityProtection(leash.getUniqueId(), previous.getOwner(), previous.getType(), previous.getCreated(), previous.getAccessed(), previous.getAccess(), previous.getEntity()));
        plugin.removeProtection(previous);
    }

    public static void cleanup(final BoltPlugin plugin, final LeashHitch leash) {
        final PersistentDataContainer container = leash.getChunk().getPersistentDataContainer();
        final NamespacedKey key = key(plugin, leash);
        if (leash.getUniqueId().toString().equals(container.get(key, PersistentDataType.STRING))) {
            container.remove(key);
        }
    }

    private static NamespacedKey key(final BoltPlugin plugin, final LeashHitch leash) {
        final Location location = leash.getLocation();
        return new NamespacedKey(plugin, "leash/%d_%d_%d".formatted(location.getBlockX(), location.getBlockY(), location.getBlockZ()));
    }
}
