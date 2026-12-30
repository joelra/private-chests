package com.simpleforapanda.privatechests.integration;

import com.simpleforapanda.privatechests.model.LockRecord;
import com.simpleforapanda.privatechests.service.AccessControlService;
import com.simpleforapanda.privatechests.service.LockService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * What the overlay mods (Jade, WTHIT, The One Probe) tell a player who looks at a locked
 * container. They run on the server and would otherwise list its items to anyone.
 *
 * @param label   e.g. "Locked by Alex"
 * @param canOpen whether this player may open the container, and so may see what is in it
 */
public record LockOverlay(String label, boolean canOpen) {

    /** Empty if there is no lock at {@code pos}, or it is suspended because its owner is banned. */
    public static Optional<LockOverlay> find(Player player, Level level, BlockPos pos) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        return LockService.findEnforcedLock(serverLevel, pos).map(lock -> describe(serverPlayer, serverLevel, lock));
    }

    private static LockOverlay describe(ServerPlayer player, ServerLevel level, LockRecord lock) {
        boolean isOwner = player.getUUID().equals(lock.getOwnerUuid());
        String owner = isOwner ? "you" : AccessControlService.getOwnerName(level.getServer(), lock);
        if (lock.getAccessMode().isPublic()) {
            return new LockOverlay("Public, owned by " + owner, true);
        }

        boolean isShared = !isOwner && AccessControlService.isListed(player, lock);
        return new LockOverlay(
            "Locked by " + owner + (isShared ? ", shared with you" : ""),
            AccessControlService.canOpen(player, lock));
    }

    /** The name a player gave the container at {@code pos}, on either half of a double chest. */
    static Optional<Component> customName(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        return LockService.findLock(serverLevel, pos).stream()
            .flatMap(lock -> lock.getContainerPositions().stream())
            .map(level::getBlockEntity)
            .filter(blockEntity -> blockEntity instanceof Nameable nameable && nameable.hasCustomName())
            .map(blockEntity -> ((Nameable) blockEntity).getCustomName())
            .findFirst();
    }
}
