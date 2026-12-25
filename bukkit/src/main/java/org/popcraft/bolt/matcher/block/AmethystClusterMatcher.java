package org.popcraft.bolt.matcher.block;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.type.AmethystCluster;
import org.bukkit.entity.EntityType;
import org.popcraft.bolt.matcher.Match;
import org.popcraft.bolt.util.EnumUtil;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public class AmethystClusterMatcher implements BlockMatcher {
    // Future: Replace with Material.ICE_CRYSTAL.
    private static final Material ICE_CRYSTAL = EnumUtil.valueOf(Material.class, "ICE_CRYSTAL").orElse(null);
    private static final EnumSet<BlockFace> CARTESIAN_FACES = EnumSet.of(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN);
    private boolean enabled;

    @Override
    public void initialize(Set<Material> protectableBlocks, Set<EntityType> protectableEntities) {
        enabled = protectableBlocks.stream().anyMatch(material -> material.equals(ICE_CRYSTAL) || material.createBlockData() instanceof AmethystCluster);
    }

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public boolean canMatch(Block block) {
        return enabled;
    }

    @Override
    public Match findMatch(Block block) {
        for (final BlockFace blockFace : CARTESIAN_FACES) {
            final Block adjacent = block.getRelative(blockFace);
            if (adjacent.getBlockData() instanceof final AmethystCluster amethystCluster && blockFace.equals(amethystCluster.getFacing())) {
                return Match.ofBlocks(Collections.singleton(adjacent));
            }
            if (adjacent.getType().equals(ICE_CRYSTAL) && adjacent.getBlockData() instanceof final Directional directional && blockFace.equals(directional.getFacing())) {
                return Match.ofBlocks(Collections.singleton(adjacent));
            }
        }
        return null;
    }
}
