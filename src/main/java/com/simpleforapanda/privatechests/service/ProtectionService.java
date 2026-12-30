package com.simpleforapanda.privatechests.service;

import com.simpleforapanda.privatechests.util.ContainerUtils;
import com.simpleforapanda.privatechests.util.SignUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What locks prevent when no player is involved: destruction and automation.
 */
public final class ProtectionService {
    private ProtectionService() {
    }

    /** Whether explosions, fire and mobs must leave the block at {@code pos} alone. */
    public static boolean isProtected(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }

        BlockState state = level.getBlockState(pos);
        if (ContainerUtils.isLockableContainer(state)) {
            return LockService.findEnforcedLock(serverLevel, pos).isPresent();
        }
        if (SignUtils.isWallSign(state)) {
            return LockService.findLockBySign(serverLevel, pos)
                .filter(lock -> !AccessControlService.isSuspended(serverLevel.getServer(), lock))
                .isPresent();
        }
        return false;
    }

    /** Whether hoppers, droppers, crafters and copper golems must not touch the container at {@code pos}. */
    public static boolean isAutomationBlocked(Level level, BlockPos pos) {
        return level instanceof ServerLevel serverLevel
            && ContainerUtils.isLockableContainer(level.getBlockState(pos))
            && LockService.findEnforcedLock(serverLevel, pos).isPresent();
    }
}
