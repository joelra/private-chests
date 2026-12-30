package com.simpleforapanda.privatechests.util;

import com.simpleforapanda.privatechests.model.ContainerKind;
import com.simpleforapanda.privatechests.model.LockRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.util.HashSet;
import java.util.Set;

/**
 * Utility methods for working with containers (chests and barrels).
 */
public class ContainerUtils {

    /**
     * Check if a block is a lockable container.
     */
    public static boolean isLockableContainer(Block block) {
        return block instanceof ChestBlock ||
               block instanceof BarrelBlock;
    }

    /**
     * Check if a block state is a lockable container.
     */
    public static boolean isLockableContainer(BlockState state) {
        return isLockableContainer(state.getBlock());
    }

    /**
     * Get all blocks in a container group (handles double chests).
     * Returns a set containing:
     * - Single chest/barrel: just that position
     * - Double chest: both chest positions
     */
    public static Set<BlockPos> getContainerGroup(Level level, BlockPos pos) {
        Set<BlockPos> group = new HashSet<>();
        BlockState state = level.getBlockState(pos);

        if (!isLockableContainer(state)) {
            return group;
        }

        group.add(pos.immutable());

        // Check if this is a double chest
        if (state.getBlock() instanceof ChestBlock) {
            ChestType chestType = state.getValue(BlockStateProperties.CHEST_TYPE);

            if (chestType != ChestType.SINGLE) {
                // Find the other half of the double chest
                Direction facing = state.getValue(ChestBlock.FACING);
                Direction offsetDir = chestType == ChestType.LEFT ? facing.getClockWise() : facing.getCounterClockWise();
                BlockPos otherPos = pos.relative(offsetDir);

                BlockState otherState = level.getBlockState(otherPos);
                if (otherState.getBlock() instanceof ChestBlock) {
                    ChestType otherType = otherState.getValue(BlockStateProperties.CHEST_TYPE);
                    if (otherType != ChestType.SINGLE) {
                        group.add(otherPos);
                    }
                }
            }
        }

        return group;
    }

    /**
     * The kind of a lockable container.
     */
    public static ContainerKind getKind(BlockState state) {
        return state.getBlock() instanceof BarrelBlock ? ContainerKind.BARREL : ContainerKind.CHEST;
    }

    /**
     * Name of a locked container for display, e.g. "Double Chest". Never loads a
     * chunk: locks saved before kinds were recorded read "Container" until someone
     * is near them.
     */
    public static String describe(ServerLevel level, LockRecord lock) {
        BlockPos pos = getPrimaryPosition(lock.getContainerPositions());
        ContainerKind kind = lock.getContainerKind().orElse(null);
        if (kind == null && level != null && level.isLoaded(pos) && isLockableContainer(level.getBlockState(pos))) {
            kind = getKind(level.getBlockState(pos));
        }
        return kind == null ? "Container" : kind.displayName(lock.getContainerPositions().size());
    }

    /**
     * Get a human-readable position string for display.
     */
    public static String positionToString(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }

    /**
     * Get the primary position for a container group (for consistent display).
     * For double chests, returns the "lower" position based on coordinate comparison.
     */
    public static BlockPos getPrimaryPosition(Set<BlockPos> positions) {
        return positions.stream()
            .min((p1, p2) -> Long.compare(p1.asLong(), p2.asLong()))
            .orElseThrow();
    }
}
