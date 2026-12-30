package com.simpleforapanda.privatechests.event;

import com.simpleforapanda.privatechests.PrivateChests;
import com.simpleforapanda.privatechests.model.LockRecord;
import com.simpleforapanda.privatechests.service.AccessControlService;
import com.simpleforapanda.privatechests.service.DenialMessages;
import com.simpleforapanda.privatechests.service.LockService;
import com.simpleforapanda.privatechests.service.PlayerAccessService;
import com.simpleforapanda.privatechests.state.LockState;
import com.simpleforapanda.privatechests.util.ContainerUtils;
import com.simpleforapanda.privatechests.util.SignUtils;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Handles block break events for protected containers and signs. Permission is
 * decided before the break; locks are only touched once the block is really gone,
 * since another mod may still cancel the break in between.
 */
public class BlockBreakHandler {
    public static void register() {
        PlayerBlockBreakEvents.BEFORE.register(BlockBreakHandler::beforeBreak);
        PlayerBlockBreakEvents.AFTER.register(BlockBreakHandler::afterBreak);
        DeniedBreakResync.register();
    }

    private static boolean beforeBreak(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity) {
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return true;
        }

        if (ContainerUtils.isLockableContainer(state)) {
            return LockService.findLock(serverLevel, pos).filter(lock -> !canBreak(serverPlayer, lock)).isEmpty()
                || deny(serverPlayer, pos, "Cannot break someone else's locked container.");
        }

        if (SignUtils.isWallSign(state)) {
            Optional<LockRecord> lock = LockService.findLockBySign(serverLevel, pos);
            boolean allowed = lock.isPresent()
                ? canBreak(serverPlayer, lock.get())
                : LockService.findDormantSign(serverLevel, pos)
                    .filter(sign -> !AccessControlService.canManage(serverPlayer, sign)).isEmpty();
            return allowed || deny(serverPlayer, pos, "You cannot break someone else's protected sign.");
        }

        return true;
    }

    private static void afterBreak(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity) {
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        LockState lockState = LockState.get(serverLevel.getServer());
        if (ContainerUtils.isLockableContainer(state)) {
            lockState.getLock(level, pos).ifPresent(lock -> afterContainerBreak(serverPlayer, serverLevel, pos, lock, lockState));
        } else if (SignUtils.isWallSign(state)) {
            lockState.removeDormantSign(level, pos);
            lockState.getLock(level, SignUtils.getAttachedPos(state, pos))
                .filter(lock -> lock.getSignPos().equals(pos))
                .ifPresent(lock -> {
                    lockState.removeLock(lock);
                    PrivateChests.LOGGER.info("Player {} broke protected sign at {}, lock removed", player.getName().getString(), pos);
                    serverPlayer.sendSystemMessage(Component.literal(
                        "Protection sign broken. Lock has been removed." + PlayerAccessService.describeLostPlayers(lock)));
                });
        }
    }

    private static void afterContainerBreak(ServerPlayer player, ServerLevel level, BlockPos pos, LockRecord lock, LockState lockState) {
        Set<BlockPos> remaining = new HashSet<>(lock.getContainerPositions());
        remaining.remove(pos);

        // Breaking one half of a double chest leaves the other half and maybe its sign
        if (!remaining.isEmpty() && SignUtils.isValidProtectionSign(level, lock.getSignPos(), remaining)) {
            lockState.replaceLock(lock, lock.withContainerPositions(remaining));
            PrivateChests.LOGGER.info("Player {} broke half of a locked chest at {}, other half stays locked", player.getName().getString(), pos);
            player.sendSystemMessage(Component.literal("Half of the locked chest broken. The other half is still protected."));
            return;
        }

        lockState.removeLock(lock);
        PrivateChests.LOGGER.info("Player {} broke locked container at {}, lock removed", player.getName().getString(), pos);
        player.sendSystemMessage(Component.literal(
            "Locked container broken. Lock has been removed." + PlayerAccessService.describeLostPlayers(lock)));
    }

    private static boolean canBreak(ServerPlayer player, LockRecord lock) {
        return AccessControlService.canManage(player, lock)
            || AccessControlService.isSuspended(player.level().getServer(), lock);
    }

    private static boolean deny(ServerPlayer player, BlockPos pos, String message) {
        DenialMessages.send(player, message);
        DeniedBreakResync.queue(player, pos);
        return false;
    }
}
