package com.simpleforapanda.privatechests.service;

import com.simpleforapanda.privatechests.PrivateChests;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Tells players why something was refused, without filling their chat when they
 * keep clicking: the same message is shown at most once per cooldown. A different
 * message is always shown right away.
 */
public final class DenialMessages {
    private static final DenialMessages INSTANCE = new DenialMessages();

    private record Key(UUID player, String message) {
    }

    private final Map<Key, Long> lastShown = new HashMap<>();

    DenialMessages() {
    }

    public static void send(ServerPlayer player, String message) {
        long cooldownNanos = TimeUnit.SECONDS.toNanos(PrivateChests.getConfig().getDenialMessageCooldownSeconds());
        if (INSTANCE.shouldShow(player.getUUID(), message, System.nanoTime(), cooldownNanos)) {
            player.sendSystemMessage(Component.literal(message));
        }
    }

    boolean shouldShow(UUID player, String message, long now, long cooldownNanos) {
        // Dropping everything that has run out also keeps the map from growing
        lastShown.values().removeIf(shownAt -> now - shownAt >= cooldownNanos);
        return lastShown.putIfAbsent(new Key(player, message), now) == null;
    }
}
