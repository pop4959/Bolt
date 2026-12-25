package org.popcraft.bolt.matcher.block;

import com.google.common.collect.ImmutableSet;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Chest;
import org.bukkit.entity.EntityType;
import org.popcraft.bolt.matcher.Match;

import java.util.Collections;
import java.util.Set;

public class ChestMatcher implements BlockMatcher {
    private static final Set<Material> CHESTS = ImmutableSet.<Material>builder().add(Material.CHEST, Material.TRAPPED_CHEST).addAll(Tag.COPPER_CHESTS.getValues()).build();
    private boolean enabled;

    @Override
    public void initialize(Set<Material> protectableBlocks, Set<EntityType> protectableEntities) {
        enabled = protectableBlocks.stream().anyMatch(CHESTS::contains);
    }

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public boolean canMatch(Block block) {
        return enabled && CHESTS.contains(block.getType());
    }

    @Override
    public Match findMatch(Block block) {
        if (block.getBlockData() instanceof final Chest chest && !Chest.Type.SINGLE.equals(chest.getType())) {
            final BlockFace adjacentFace = switch (chest.getFacing()) {
                case NORTH:
                    yield chest.getType() == Chest.Type.LEFT ? BlockFace.EAST : BlockFace.WEST;
                case SOUTH:
                    yield chest.getType() == Chest.Type.LEFT ? BlockFace.WEST : BlockFace.EAST;
                case EAST:
                    yield chest.getType() == Chest.Type.LEFT ? BlockFace.SOUTH : BlockFace.NORTH;
                case WEST:
                    yield chest.getType() == Chest.Type.LEFT ? BlockFace.NORTH : BlockFace.SOUTH;
                default:
                    yield null;
            };
            if (adjacentFace != null) {
                final Block adjacent = block.getRelative(adjacentFace);
                if (adjacent.getBlockData() instanceof Chest) {
                    return Match.ofBlocks(Collections.singleton(adjacent));
                }
            }
        }
        return null;
    }
}
