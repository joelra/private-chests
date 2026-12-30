package com.simpleforapanda.privatechests.event;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Restores a sign's text on the client after a denied break.
 *
 * <p>The client removes the block right away and only puts it back, blank, when the
 * server acknowledges the action at the end of the player's tick. Text sent before
 * that point is thrown away, so it is sent at the end of the server tick instead.
 */
final class DeniedBreakResync {
    private record Pending(ServerPlayer player, BlockPos pos) {
    }

    private static final List<Pending> PENDING = new ArrayList<>();

    private DeniedBreakResync() {
    }

    static void register() {
        ServerTickEvents.END_SERVER_TICK.register(DeniedBreakResync::flush);
    }

    static void queue(ServerPlayer player, BlockPos pos) {
        PENDING.add(new Pending(player, pos.immutable()));
    }

    private static void flush(MinecraftServer server) {
        for (Pending pending : PENDING) {
            ServerPlayer player = pending.player();
            if (player.hasDisconnected() || !player.level().isLoaded(pending.pos())) {
                continue;
            }
            BlockEntity blockEntity = player.level().getBlockEntity(pending.pos());
            if (blockEntity != null && blockEntity.getUpdatePacket() != null) {
                player.connection.send(blockEntity.getUpdatePacket());
            }
        }
        PENDING.clear();
    }
}
