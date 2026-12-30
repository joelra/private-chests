package com.simpleforapanda.privatechests.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.simpleforapanda.privatechests.PrivateChests;
import com.simpleforapanda.privatechests.model.LockRecord;
import com.simpleforapanda.privatechests.service.AccessControlService;
import com.simpleforapanda.privatechests.service.LockService;
import com.simpleforapanda.privatechests.service.PlayerAccessService;
import com.simpleforapanda.privatechests.state.LockState;
import com.simpleforapanda.privatechests.util.ContainerUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Player-facing {@code /lock} commands.
 *
 * <ul>
 *   <li>{@code /lock list}                    – list all containers you have locked</li>
 *   <li>{@code /lock info <pos>}               – show details about a lock (owner or admin only)</li>
 *   <li>{@code /lock add <player>}             – give a player access to the container you are looking at</li>
 *   <li>{@code /lock remove <player>}          – take back access given with {@code add}</li>
 *   <li>{@code /lock transfer <player> <pos>}  – transfer ownership of a lock to another player</li>
 * </ul>
 *
 * All sub-commands are accessible to every player.  All but {@code list}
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
                .then(Commands.literal("add")
                    .then(Commands.argument("player", playerNameArgument())
                        .suggests(suggest(PlayerLockCommand::playersToAdd))
                        .executes(ctx -> executeOnLookedAtLock(ctx, PlayerAccessService::add))
                    )
                )
                .then(Commands.literal("remove")
                    .then(Commands.argument("player", playerNameArgument())
                        .suggests(suggest(PlayerLockCommand::playersToRemove))
                        .executes(ctx -> executeOnLookedAtLock(ctx, PlayerAccessService::remove))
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
    // /lock add <player> and /lock remove <player>
    // -------------------------------------------------------------------------

    @FunctionalInterface
    private interface AccessChange {
        PlayerAccessService.Result apply(MinecraftServer server, LockRecord lock, String playerName);
    }

    private static int executeOnLookedAtLock(CommandContext<CommandSourceStack> ctx, AccessChange change) {
        CommandSourceStack source = ctx.getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("This command must be run by a player."));
            return 0;
        }

        Optional<LockRecord> lock = findLookedAtLock(player);
        if (lock.isEmpty()) {
            source.sendFailure(Component.literal("Look at a locked chest or barrel, or its sign, and try again."));
            return 0;
        }
        if (!AccessControlService.canManage(player, lock.get())) {
            source.sendFailure(Component.literal("You do not own this lock."));
            return 0;
        }

        String name = StringArgumentType.getString(ctx, "player").trim();
        PlayerAccessService.Result result = change.apply(source.getServer(), lock.get(), name);
        if (!result.success()) {
            source.sendFailure(Component.literal(result.message()));
            return 0;
        }
        PrivateChests.LOGGER.info("Player {} changed access to the lock at {}: {}",
            player.getName().getString(), lock.get().getSignPos(), result.message());
        LockCommandHelper.send(source, result.message());
        return 1;
    }

    /** The lock on the container the player is looking at within reach, or whose sign they are looking at. */
    private static Optional<LockRecord> findLookedAtLock(ServerPlayer player) {
        if (!(player.pick(player.blockInteractionRange(), 1.0F, false) instanceof BlockHitResult hit)
            || hit.getType() == HitResult.Type.MISS) {
            return Optional.empty();
        }
        return LockService.findLock(player.level(), hit.getBlockPos())
            .or(() -> LockService.findLockBySign(player.level(), hit.getBlockPos()));
    }

    private static Stream<String> playersToAdd(ServerPlayer source) {
        Optional<LockRecord> lock = findLockToSuggestFor(source);
        return source.level().getServer().getPlayerList().getPlayers().stream()
            .filter(player -> lock.isEmpty()
                || !player.getUUID().equals(lock.get().getOwnerUuid()) && !AccessControlService.isListed(player, lock.get()))
            .map(player -> player.getName().getString());
    }

    private static Stream<String> playersToRemove(ServerPlayer source) {
        return findLockToSuggestFor(source).stream().flatMap(lock -> lock.getNamesAddedByCommand().stream());
    }

    /** Only locks the player may manage, so that others can't read who has access from the suggestions. */
    private static Optional<LockRecord> findLockToSuggestFor(ServerPlayer player) {
        return findLookedAtLock(player).filter(lock -> AccessControlService.canManage(player, lock));
    }

    // 26.4 only accepts Minecraft's own arguments and suggestions, not Brigadier's

    /** The rest of the line, since Bedrock names may contain spaces. */
    private static ArgumentType<String> playerNameArgument() {
        //? if >=26.4 {
        return net.minecraft.commands.arguments.StringArgument.greedyString();
        //?} else {
        /*return StringArgumentType.greedyString();
        *///?}
    }

    private static SuggestionProvider<CommandSourceStack> suggest(Function<ServerPlayer, Stream<String>> names) {
        //? if >=26.4 {
        net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion suggestion =
            (server, ctx, builder) -> suggest(ctx.getSource().entity(), names, builder);
        return suggestion.toBrigadier();
        //?} else {
        /*return (ctx, builder) -> suggest(ctx.getSource().getEntity(), names, builder);
        *///?}
    }

    private static CompletableFuture<Suggestions> suggest(Entity source, Function<ServerPlayer, Stream<String>> names, SuggestionsBuilder builder) {
        if (source instanceof ServerPlayer player) {
            names.apply(player)
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(builder.getRemainingLowerCase()))
                .forEach(builder::suggest);
        }
        return builder.buildFuture();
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
