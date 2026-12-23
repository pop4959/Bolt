package org.popcraft.bolt.util;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.SetMultimap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Painting;
import org.bukkit.util.NumberConversions;
import org.bukkit.util.Vector;
import org.popcraft.bolt.BoltPlugin;
import org.popcraft.bolt.protection.EntityProtection;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class HangingCache {
    // Future: Replace with EntityType.CUSHION
    private static final EntityType CUSHION = EnumUtil.valueOf(EntityType.class, "CUSHION").orElse(null);
    private static final Set<String> CACHED_TYPES = Set.of("ITEM_FRAME", "GLOW_ITEM_FRAME", "PAINTING", "CUSHION");

    private final SetMultimap<BlockLocation, Entity> blockSupporting = HashMultimap.create();
    private final Map<UUID, Entry> entries = new HashMap<>();
    private final BoltPlugin plugin;
    private final boolean enabled;

    private record Entry(Entity entity, List<BlockLocation> supports) {
    }

    public HangingCache(BoltPlugin plugin, boolean enabled) {
        this.plugin = plugin;
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Adds every protected entity that is already loaded. Entities can be loaded before Bolt is enabled (for example in
     * forceloaded chunks during startup, or on a plugin reload)
     */
    public void addLoadedEntities() {
        if (!this.enabled) {
            return;
        }
        for (final World world : Bukkit.getWorlds()) {
            for (final Entity entity : world.getEntities()) {
                if (isCachedType(entity) && plugin.isProtectedExact(entity)) {
                    addToCache(entity);
                }
            }
        }
    }

    public void onProtectionSaved(final EntityProtection protection) {
        if (!this.enabled || !CACHED_TYPES.contains(protection.getEntity()) || containsEntity(protection.getId())) {
            return;
        }
        if (!Bukkit.isPrimaryThread()) {
            SchedulerUtil.schedule(plugin, Bukkit.getConsoleSender(), () -> onProtectionSaved(protection));
            return;
        }
        final Entity entity = Bukkit.getEntity(protection.getId());
        // If the entity isn't loaded, it is added by the EntitiesLoadEvent listener once it is.
        if (entity != null) {
            addToCache(entity);
        }
    }

    public void onProtectionRemoved(final EntityProtection protection) {
        if (!this.enabled) {
            return;
        }
        removeFromCache(protection.getId());
    }

    public synchronized void addToCache(Entity entity) {
        if (!this.enabled || !isCachedType(entity)) {
            return;
        }
        // Replace any existing entry, since the entity may have been moved
        removeFromCache(entity.getUniqueId());
        final List<BlockLocation> supports = new ArrayList<>();
        if (entity instanceof ItemFrame itemFrame) {
            Block block = itemFrame.getLocation().getBlock().getRelative(itemFrame.getAttachedFace());
            supports.add(new BlockLocation(block.getWorld().getName(), block.getX(), block.getY(), block.getZ()));
        } else if (entity instanceof Painting painting) {
            int width = painting.getArt().getBlockWidth();
            int height = painting.getArt().getBlockHeight();
            double halfWidth = (double) width / 2 - 0.5;
            double halfHeight = (double) height / 2 - 0.5;
            Vector forward = painting.getAttachedFace().getDirection();
            // Rotate 90° clockwise
            int rightX = (int) -forward.getZ();
            int rightZ = (int) forward.getX();
            Location bottomLeft = painting.getLocation().add(forward).add(halfWidth * -rightX, -halfHeight, halfWidth * -rightZ);
            String world = bottomLeft.getWorld().getName();

            for (int h = 0; h < width; h++) {
                for (int v = 0; v < height; v++) {
                    supports.add(new BlockLocation(world, bottomLeft.getBlockX() + h * rightX, bottomLeft.getBlockY() + v, bottomLeft.getBlockZ() + h * rightZ));
                }
            }
        } else {
            Location location = entity.getLocation();
            // Cushions may be "in" blocks (i.e. on a slab)
            supports.add(new BlockLocation(location.getWorld().getName(), location.getBlockX(), NumberConversions.ceil(location.getY()) - 1, location.getBlockZ()));
        }
        for (final BlockLocation support : supports) {
            blockSupporting.put(support, entity);
        }
        entries.put(entity.getUniqueId(), new Entry(entity, supports));
    }

    public void removeFromCache(Entity entity) {
        if (!this.enabled) {
            return;
        }
        removeFromCache(entity.getUniqueId());
    }

    private synchronized void removeFromCache(UUID uuid) {
        final Entry entry = entries.remove(uuid);
        if (entry == null) {
            return;
        }
        for (final BlockLocation support : entry.supports()) {
            blockSupporting.remove(support, entry.entity());
        }
    }

    public boolean entityInCache(Entity entity) {
        if (!this.enabled) {
            return false;
        }
        return containsEntity(entity.getUniqueId());
    }

    private synchronized boolean containsEntity(UUID uuid) {
        return entries.containsKey(uuid);
    }

    public synchronized Collection<Entity> entitiesSupportedByBlock(Block block) {
        if (!this.enabled) {
            return Set.of();
        }
        BlockLocation support = new BlockLocation(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        return Set.copyOf(blockSupporting.get(support));
    }

    private static boolean isCachedType(Entity entity) {
        return entity instanceof ItemFrame || entity instanceof Painting || entity.getType().equals(CUSHION);
    }
}
