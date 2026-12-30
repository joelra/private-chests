package com.simpleforapanda.privatechests.service;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static com.simpleforapanda.privatechests.service.DenialMessages.COOLDOWN_NANOS;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DenialMessagesTest {

    private static final UUID PLAYER_A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID PLAYER_B = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    private final DenialMessages messages = new DenialMessages();

    @Test
    void repeatsAreHiddenUntilTheCooldownIsOver() {
        assertTrue(messages.shouldShow(PLAYER_A, "no", 0));
        assertFalse(messages.shouldShow(PLAYER_A, "no", 1));
        assertFalse(messages.shouldShow(PLAYER_A, "no", COOLDOWN_NANOS - 1));

        // Hidden repeats must not extend the wait, or a steady clicker never sees it again
        assertTrue(messages.shouldShow(PLAYER_A, "no", COOLDOWN_NANOS));
    }

    @Test
    void otherMessagesAndPlayersAreNotHeldBack() {
        messages.shouldShow(PLAYER_A, "no", 0);

        assertTrue(messages.shouldShow(PLAYER_A, "different", 1));
        assertTrue(messages.shouldShow(PLAYER_B, "no", 1));
    }
}
