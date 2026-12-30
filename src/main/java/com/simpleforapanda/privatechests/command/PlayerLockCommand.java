package com.simpleforapanda.privatechests.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.simpleforapanda.privatechests.PrivateChests;
import com.simpleforapanda.privatechests.model.LockRecord;
import com.simpleforapanda.privatechests.service.AccessControlService;
import com.simpleforapanda.privatechests.state.LockState;
import com.simpleforapanda.privatechests.util.ContainerUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;
import java.util.Set;

/**
 * Player-facing {@code /lock} commands.
 *
 * <ul>
 *   <li>{@code /lock list}                    – list all containers you have locked</li>
 *   <li>{@code /lock info <pos>}               – show details about a lock (owner or admin only)</li>
 *   <li>{@code /lock transfer <player> <pos>}  – transfer ownership of a lock to another player</li>
 * </ul>
 *
 * All sub-commands are accessible to every player.  {@code info} and {@code transfer}
 * require the caller to own the lock, unless they are an admin.
 */
public class PlayerLockCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("lock")
                .then(Commands.literal("list")
                    .executes(PlayerLockCommand::executeList)
                )
                .then(Commands.literal("info")
                    .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(PlayerLockCommand::executeInfo)
                    )
                )
                .then(Commands.literal("transfer")
                    .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                            .executes(PlayerLockCommand::executeTransfer)
                        )
                    )
                )
        );
    }

    // -------------------------------------------------------------------------
    // /lock list
    // -------------------------------------------------------------------------

    private static int executeList(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("This command must be run by a player."));
            return 0;
        }

        MinecraftServer server = source.getServer();
        LockState lockState = LockState.get(server);
        Set<LockRecord> myLocks = lockState.getLocksByOwner(player.getUUID());

        if (myLocks.isEmpty()) {
            source.sendSuccess(() -> Component.literal("You have no protected containers."), false);
            return 0;
        }

        int maxLocks = PrivateChests.getConfig().getMaxLocksPerPlayer();
        String limitSuffix = maxLocks > 0 ? " / " + maxLocks : "";
        LockCommandHelper.send(source, "===== Your Protected Containers (" + myLocks.size() + limitSuffix + ") =====");
        for (LockRecord lock : myLocks) {
            LockCommandHelper.send(source, "  " + LockCommandHelper.describe(server, lock)
                + " | Mode: " + LockCommandHelper.modeName(lock)
                + " | Allowed: " + LockCommandHelper.allowedUsers(lock, "(none)"));
        }

        return myLocks.size();
    }

    // -------------------------------------------------------------------------
    // /lock info <pos>
    // -------------------------------------------------------------------------

    private static int executeInfo(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("This command must be run by a player."));
            return 0;
        }

        Optional<LockRecord> lock = findManageableLock(ctx, player);
        lock.ifPresent(found -> LockCommandHelper.sendInfo(source, found));
        return lock.isPresent() ? 1 : 0;
    }

    /** The lock at {@code pos}, provided the player owns it or is an admin; tells them otherwise. */
    private static Optional<LockRecord> findManageableLock(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        return LockCommandHelper.findLockOrFail(ctx).filter(lock -> {
            if (AccessControlService.canManage(player, lock)) {
                return true;
            }
            ctx.getSource().sendFailure(Component.literal(
                "You do not own the lock at " + ContainerUtils.positionToString(BlockPosArgument.getBlockPos(ctx, "pos"))));
            return false;
        });
    }

    // -------------------------------------------------------------------------
    // /lock transfer <player> <pos>
    // -------------------------------------------------------------------------

    private static int executeTransfer(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        if (!(source.getEntity() instanceof ServerPlayer callerPlayer)) {
            source.sendFailure(Component.literal("This command must be run by a player."));
            return 0;
        }

        ServerPlayer targetPlayer = EntityArgument.getPlayer(ctx, "player");
        String newOwner = targetPlayer.getName().getString();
        Optional<LockRecord> found = findManageableLock(ctx, callerPlayer);
        if (found.isEmpty()) {
            return 0;
        }

        LockRecord lock = found.get();
        if (targetPlayer.getUUID().equals(lock.getOwnerUuid())) {
            source.sendFailure(Component.literal(newOwner + " already owns this lock."));
            return 0;
        }

        // Enforce per-player limit for the new owner (the target is exempt if they are an admin)
        LockState lockState = LockState.get(source.getServer());
        int maxLocks = PrivateChests.getConfig().getMaxLocksPerPlayer();
        if (maxLocks > 0
            && !AccessControlService.isAdmin(targetPlayer)
            && lockState.countLocksForPlayer(targetPlayer.getUUID()) >= maxLocks) {
            source.sendFailure(Component.literal(newOwner + " has reached their lock limit of " + maxLocks + "."));
            return 0;
        }

        lockState.replaceLock(lock, lock.withOwner(targetPlayer.getUUID(), newOwner));

        String position = ContainerUtils.positionToString(BlockPosArgument.getBlockPos(ctx, "pos"));
        PrivateChests.LOGGER.info("Player {} transferred lock at {} to {}", callerPlayer.getName().getString(), position, newOwner);
        source.sendSuccess(() -> Component.literal("Lock at " + position + " transferred to " + newOwner + "."), true);
        targetPlayer.sendSystemMessage(Component.literal(
            callerPlayer.getName().getString() + " has transferred a locked container to you at " + position + "."));
        return 1;
    }
}
