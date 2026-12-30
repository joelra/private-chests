package com.simpleforapanda.privatechests.service;

import com.simpleforapanda.privatechests.PrivateChests;
import com.simpleforapanda.privatechests.model.DormantSignRecord;
import com.simpleforapanda.privatechests.model.LockRecord;
import com.simpleforapanda.privatechests.state.LockState;
import com.simpleforapanda.privatechests.util.ContainerUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.Level;

import java.util.Locale;
import java.util.Optional;

/**
 * Service for checking access control on protected containers.
 */
public class AccessControlService {
    public static AccessResult canAccess(ServerPlayer player, Level level, BlockPos containerPos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return AccessResult.allow();
        }

        Optional<LockRecord> enforcedLock = LockService.findEnforcedLock(serverLevel, containerPos);
        if (enforcedLock.isEmpty()) {
            return AccessResult.allow();
        }

        LockRecord lock = enforcedLock.get();
        String name = player.getName().getString();
        String floodgatePrefix = PrivateChests.getConfig().getFloodgatePrefix();
        if (canOpen(player, lock)) {
            if (!canManage(player, lock) && isListed(player, lock)) {
                LockRecord withPlayer = lock.withKnownPlayer(player.getUUID(), name, floodgatePrefix);
                if (withPlayer != lock) {
                    LockState.get(serverLevel.getServer()).replaceLock(lock, withPlayer);
                }
            }
            return AccessResult.allow();
        }

        String ownerName = getOwnerName(serverLevel.getServer(), lock);
        String containerType = ContainerUtils.describe(serverLevel, lock).toLowerCase(Locale.ROOT);
        return AccessResult.deny("Cannot open " + ownerName + "'s protected " + containerType + ". "
            + (lock.isNameListed(name, floodgatePrefix)
                ? "The sign lists your name for a different account. The owner can remove it, then add it again."
                : "Permission denied."));
    }

    /** Ties the names on a sign to the accounts of players who are online while it is written. */
    static LockRecord withOnlinePlayers(MinecraftServer server, LockRecord lock) {
        String floodgatePrefix = PrivateChests.getConfig().getFloodgatePrefix();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            lock = lock.withKnownPlayer(player.getUUID(), player.getName().getString(), floodgatePrefix);
        }
        return lock;
    }

    /** Whether the lock lets the player in. Only looks, so unlike opening it never ties a name to an account. */
    public static boolean canOpen(ServerPlayer player, LockRecord lock) {
        return lock.getAccessMode().isPublic() || canManage(player, lock) || isListed(player, lock);
    }

    /** Whether the player is one of those the owner gave access. */
    public static boolean isListed(ServerPlayer player, LockRecord lock) {
        return lock.isUserAllowed(player.getUUID(), player.getName().getString(), PrivateChests.getConfig().getFloodgatePrefix());
    }

    /** Whether the player may edit, extend, transfer or remove this lock. */
    public static boolean canManage(ServerPlayer player, LockRecord lock) {
        return player.getUUID().equals(lock.getOwnerUuid()) || isAdmin(player);
    }

    public static boolean canManage(ServerPlayer player, DormantSignRecord dormantSign) {
        return player.getUUID().equals(dormantSign.getOwnerUuid()) || isAdmin(player);
    }

    public static boolean isAdmin(ServerPlayer player) {
        return hasAdminPermission(player.permissions());
    }

    public static boolean hasAdminPermission(PermissionSet permissions) {
        return permissions.hasPermission(getAdminPermission());
    }

    public static Permission getAdminPermission() {
        // Config validation clamps the level to 1-4; anything else falls through
        // to the strictest permission rather than granting everyone admin.
        return switch (PrivateChests.getConfig().getAdminPermissionLevel()) {
            case 1 -> Permissions.COMMANDS_MODERATOR;
            case 2 -> Permissions.COMMANDS_GAMEMASTER;
            case 3 -> Permissions.COMMANDS_ADMIN;
            default -> Permissions.COMMANDS_OWNER;
        };
    }

    /** Whether the lock is currently not enforced because its owner is banned. */
    public static boolean isSuspended(MinecraftServer server, LockRecord lock) {
        if (!PrivateChests.getConfig().isDisableProtectionIfOwnerBanned()) {
            return false;
        }
        // isBanned alone still reports bans that have run out; get() drops those first
        var bans = server.getPlayerList().getBans();
        NameAndId owner = new NameAndId(lock.getOwnerUuid(), lock.getOwnerName());
        return bans.isBanned(owner) && bans.get(owner) != null;
    }

    public static String getOwnerName(MinecraftServer server, LockRecord lock) {
        var onlinePlayer = server.getPlayerList().getPlayer(lock.getOwnerUuid());
        return onlinePlayer != null ? onlinePlayer.getName().getString() : lock.getOwnerName();
    }

    public record AccessResult(boolean allowed, String message) {
        public static AccessResult allow() {
            return new AccessResult(true, null);
        }

        public static AccessResult deny(String message) {
            return new AccessResult(false, message);
        }
    }
}
