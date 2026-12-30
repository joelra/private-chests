package com.simpleforapanda.privatechests.service;

import com.simpleforapanda.privatechests.PrivateChests;
import com.simpleforapanda.privatechests.model.LockRecord;
import com.simpleforapanda.privatechests.state.LockState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * Gives players access by command, for when there is no room left on the sign.
 * The sign's text never changes; these players are only saved with the lock.
 */
public class PlayerAccessService {
    /** Longer than any Java or Bedrock name, with room for a Floodgate prefix. */
    private static final int MAX_NAME_LENGTH = 32;

    /** What to tell the player who ran the command. */
    public record Result(boolean success, String message) {
        private static Result done(String message) {
            return new Result(true, message);
        }

        private static Result refused(String message) {
            return new Result(false, message);
        }
    }

    public static Result add(MinecraftServer server, LockRecord lock, String typedName) {
        Optional<ServerPlayer> online = findOnline(server, typedName);
        String name = online.map(player -> player.getName().getString()).orElse(typedName);
        if (name.length() > MAX_NAME_LENGTH) {
            return Result.refused("That is too long for a player name.");
        }
        if (isOwner(lock, online, name)) {
            return Result.refused(name + " owns this container.");
        }
        boolean hasAccess = online.isPresent()
            ? AccessControlService.isListed(online.get(), lock)
            : lock.isNameListed(name, floodgatePrefix());
        if (hasAccess) {
            return Result.refused(name + " already has access.");
        }

        LockRecord updated = lock.withPlayerAdded(name);
        LockState.get(server).replaceLock(lock, AccessControlService.withOnlinePlayers(server, updated));

        String message = lock.getAccessMode().isPublic()
            ? "Added " + name + ". This container is public, so this only matters once you make it private."
            : "Added " + name + ". They can now open this container.";
        return Result.done(online.isPresent() ? message : message + " They are not online, so check that the name is spelled right.");
    }

    public static Result remove(MinecraftServer server, LockRecord lock, String typedName) {
        LockRecord updated = lock.withPlayerRemoved(typedName, floodgatePrefix());
        boolean isOnSign = updated.isNameListed(typedName, floodgatePrefix());
        if (updated == lock) {
            return Result.refused(isOnSign
                ? typedName + " is on the sign. Edit the sign to remove them."
                : typedName + " was not added to this container.");
        }

        LockState.get(server).replaceLock(lock, updated);
        return Result.done("Removed " + typedName + "."
            + (isOnSign ? " They are also on the sign, so edit it to take away their access." : ""));
    }

    /** To go after the message that a lock is gone, since these players are not on the sign to be copied from. */
    public static String describeLostPlayers(LockRecord removedLock) {
        return removedLock.getNamesAddedByCommand().isEmpty()
            ? ""
            : " These players added with /lock add lost their access: " + String.join(", ", removedLock.getNamesAddedByCommand()) + ".";
    }

    private static boolean isOwner(LockRecord lock, Optional<ServerPlayer> online, String name) {
        return online.isPresent()
            ? online.get().getUUID().equals(lock.getOwnerUuid())
            : name.equalsIgnoreCase(lock.getOwnerName());
    }

    private static Optional<ServerPlayer> findOnline(MinecraftServer server, String name) {
        return Optional.ofNullable(server.getPlayerList().getPlayerByName(name));
    }

    private static String floodgatePrefix() {
        return PrivateChests.getConfig().getFloodgatePrefix();
    }
}
