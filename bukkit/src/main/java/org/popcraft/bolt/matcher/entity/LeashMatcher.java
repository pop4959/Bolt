package org.popcraft.bolt.matcher.entity;

import io.papermc.paper.entity.Leashable;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LeashHitch;
import org.popcraft.bolt.matcher.Match;

import java.util.Set;

public class LeashMatcher implements EntityMatcher {
    private boolean enabled;

    @Override
    public void initialize(Set<Material> protectableBlocks, Set<EntityType> protectableEntities) {
        enabled = protectableEntities.contains(EntityType.LEASH_KNOT);
    }

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public boolean canMatch(Entity entity) {
        return enabled && entity instanceof final Leashable leashable && leashable.isLeashed();
    }

    @Override
    public Match findMatch(Entity entity) {
        if (entity instanceof final Leashable leashable && leashable.getLeashHolder() instanceof final LeashHitch leash) {
            return Match.ofEntities(Set.of(leash));
        }
        return null;
    }
}
