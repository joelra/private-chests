package com.simpleforapanda.privatechests.command;

import com.mojang.brigadier.context.CommandContext;
import com.simpleforapanda.privatechests.model.LockRecord;
import com.simpleforapanda.privatechests.service.AccessControlService;
import com.simpleforapanda.privatechests.service.LockService;
import com.simpleforapanda.privatechests.util.ContainerUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Lookup and formatting shared by the player and admin commands.
 */
final class LockCommandHelper {
    private LockCommandHelper() {
    }

    /** The lock at the command's {@code pos} argument; tells the source if there is none. */
    static Optional<LockRecord> findLockOrFail(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        BlockPos pos = BlockPosArgument.getBlockPos(ctx, "pos");

        Optional<LockRecord> lock = LockService.findLockWithoutLoading(level, pos);
        if (lock.isEmpty()) {
            boolean isKnownNotContainer = level.isLoaded(pos) && !ContainerUtils.isLockableContainer(level.getBlockState(pos));
            source.sendFailure(Component.literal(
                (isKnownNotContainer ? "No lockable container found at " : "No lock found at ") + ContainerUtils.positionToString(pos)));
        }
        return lock;
    }

    static void send(CommandSourceStack source, String line) {
        source.sendSuccess(() -> Component.literal(line), false);
    }

    /** E.g. "Double Chest at 10, 64, -20 (minecraft:the_nether)"; the overworld is left out. */
    static String describe(MinecraftServer server, LockRecord lock) {
        return ContainerUtils.describe(server.getLevel(lock.getDimension()), lock) + " at " + position(lock);
    }

    static void sendInfo(CommandSourceStack source, LockRecord lock) {
        MinecraftServer server = source.getServer();
        send(source, "===== Lock Information =====");
        send(source, "Container: " + ContainerUtils.describe(server.getLevel(lock.getDimension()), lock));
        send(source, "Location: " + position(lock));
        send(source, "Owner: " + AccessControlService.getOwnerName(server, lock));
        send(source, "Mode: " + modeName(lock));
        send(source, "Allowed Users: " + allowedUsers(lock, "(none - owner only)"));
    }

    static String modeName(LockRecord lock) {
        return lock.getAccessMode().name().toLowerCase(Locale.ROOT);
    }

    static String allowedUsers(LockRecord lock, String ifNone) {
        if (lock.getAccessMode().isPublic()) {
            return "everyone";
        }
        List<String> users = new ArrayList<>(lock.getNamesOnSign());
        lock.getNamesAddedByCommand().forEach(name -> users.add(name + " (added by command)"));
        return users.isEmpty() ? ifNone : String.join(", ", users);
    }

    private static String position(LockRecord lock) {
        String position = ContainerUtils.positionToString(ContainerUtils.getPrimaryPosition(lock.getContainerPositions()));
        return lock.getDimension().equals(Level.OVERWORLD) ? position : position + " (" + lock.getDimension().identifier() + ")";
    }
}
