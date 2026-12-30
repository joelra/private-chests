package com.simpleforapanda.privatechests.model;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AllowedUserTest {

    private static final UUID JAVA_STEVE = UUID.fromString("d1b57f4a-9799-4a6a-8dc0-59f481bfff40");
    private static final UUID OTHER_JAVA = UUID.fromString("0a4f2c86-3a5e-4a7b-9c6d-2f1e8b7a6c5d");
    private static final UUID BEDROCK_STEVE = new UUID(0L, 2535412345678901L);
    private static final UUID OTHER_BEDROCK = new UUID(0L, 2535498765432109L);

    private static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void anyoneWithTheNameIsAllowedUntilTheAccountIsKnown() {
        AllowedUser steve = AllowedUser.unknown("Steve");

        assertTrue(steve.allows(JAVA_STEVE, "Steve", "."));
        assertTrue(steve.allows(OTHER_JAVA, "steve", "."));
        assertFalse(steve.allows(JAVA_STEVE, "Alex", "."));
    }

    @Test
    void knownAccountKeepsAccessAfterRenaming() {
        AllowedUser steve = AllowedUser.unknown("Steve").withPlayer(JAVA_STEVE, "Steve", ".");

        assertTrue(steve.allows(JAVA_STEVE, "Steven", "."));
    }

    @Test
    void whoeverTakesOverTheNameIsRefused() {
        AllowedUser steve = AllowedUser.unknown("Steve").withPlayer(JAVA_STEVE, "Steve", ".");

        assertFalse(steve.allows(OTHER_JAVA, "Steve", "."));
        assertSame(steve, steve.withPlayer(OTHER_JAVA, "Steve", "."));
    }

    @Test
    void javaAndBedrockPlayersShareAnEntryWithTheirOwnAccounts() {
        AllowedUser steve = AllowedUser.unknown("Steve").withPlayer(JAVA_STEVE, "Steve", ".");
        assertTrue(steve.allows(BEDROCK_STEVE, ".Steve", "."));

        steve = steve.withPlayer(BEDROCK_STEVE, ".Steve", ".");

        assertTrue(steve.allows(JAVA_STEVE, "Steve", "."));
        assertTrue(steve.allows(BEDROCK_STEVE, ".NewGamertag", "."));
        assertFalse(steve.allows(OTHER_BEDROCK, ".Steve", "."));
        assertFalse(steve.allows(OTHER_JAVA, "Steve", "."));
    }

    @Test
    void playersWithAnotherNameAreNotTied() {
        AllowedUser steve = AllowedUser.unknown("Steve");

        assertSame(steve, steve.withPlayer(OTHER_JAVA, "Alex", "."));
    }

    @Test
    void offlineModeAccountsAreNotTiedSoAMoveToOnlineModeIsSeamless() {
        AllowedUser steve = AllowedUser.unknown("Steve");
        UUID offlineSteve = offlineUuid("Steve");

        assertTrue(steve.allows(offlineSteve, "Steve", "."));
        assertSame(steve, steve.withPlayer(offlineSteve, "Steve", "."));
        assertTrue(steve.allows(JAVA_STEVE, "Steve", "."));
    }

    @Test
    void offlineModeAccountCannotStandInForAKnownOne() {
        AllowedUser steve = AllowedUser.unknown("Steve").withPlayer(JAVA_STEVE, "Steve", ".");

        assertFalse(steve.allows(offlineUuid("Steve"), "Steve", "."));
    }

    @Test
    void damagedAccountIsReadAsUnknown() {
        var tag = AllowedUser.unknown("Steve").withPlayer(JAVA_STEVE, "Steve", ".").toNbt();
        tag.putString("JavaUuid", "not a uuid");

        assertEquals(AllowedUser.unknown("Steve"), AllowedUser.fromNbt("Steve", tag));
    }
}
