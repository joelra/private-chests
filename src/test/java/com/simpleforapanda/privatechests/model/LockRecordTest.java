package com.simpleforapanda.privatechests.model;

import com.simpleforapanda.privatechests.TestBootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LockRecordTest {

    private static final UUID OWNER_UUID = UUID.fromString("d1b57f4a-9799-4a6a-8dc0-59f481bfff40");
    private static final UUID GUEST_UUID = UUID.fromString("0a4f2c86-3a5e-4a7b-9c6d-2f1e8b7a6c5d");
    private static final UUID STRANGER_UUID = UUID.fromString("7c1e5b0a-6d2f-4e8c-a1b3-9f8e7d6c5b4a");

    @BeforeAll
    static void bootstrap() {
        TestBootstrap.init();
    }

    private static LockRecord sampleRecord() {
        return new LockRecord(
            Level.NETHER,
            OWNER_UUID,
            "Owner",
            new BlockPos(10, 64, -20),
            Set.of(new BlockPos(10, 64, -21), new BlockPos(11, 64, -21)),
            AccessMode.PUBLIC,
            Set.of("Alice", "Bob"),
            1000L,
            2000L
        );
    }

    @Test
    void nbtRoundTripPreservesAllFields() {
        LockRecord original = sampleRecord();
        LockRecord restored = LockRecord.fromNbt(original.toNbt());

        assertEquals(original, restored);
        assertEquals(original.getDimension(), restored.getDimension());
        assertEquals(original.getOwnerName(), restored.getOwnerName());
        assertEquals(original.getCreatedAt(), restored.getCreatedAt());
        assertEquals(original.getLastUpdatedAt(), restored.getLastUpdatedAt());
    }

    @Test
    void recordsWithoutDimensionTagMigrateToOverworld() {
        CompoundTag tag = sampleRecord().toNbt();
        tag.remove("Dimension");

        LockRecord restored = LockRecord.fromNbt(tag);

        assertEquals(Level.OVERWORLD, restored.getDimension());
    }

    @Test
    void isUserAllowedMatchesCaseInsensitively() {
        LockRecord record = recordWithAllowedUsers("Steve_Jobs");

        assertTrue(record.isUserAllowed(GUEST_UUID, "STEVE_JOBS", "."));
        assertTrue(record.isUserAllowed(GUEST_UUID, "steve_jobs", "."));
    }

    @Test
    void isUserAllowedTreatsUnderscoresAsSpaces() {
        LockRecord record = recordWithAllowedUsers("Steve_Jobs");

        assertTrue(record.isUserAllowed(GUEST_UUID, "Steve Jobs", "."));
    }

    @Test
    void isUserAllowedStripsFloodgatePrefix() {
        LockRecord record = recordWithAllowedUsers("BedrockPlayer");

        assertTrue(record.isUserAllowed(GUEST_UUID, ".BedrockPlayer", "."));
        assertFalse(record.isUserAllowed(GUEST_UUID, ".BedrockPlayer", ""));
    }

    @Test
    void isUserAllowedRejectsUnlistedAndNullNames() {
        LockRecord record = recordWithAllowedUsers("Alice");

        assertFalse(record.isUserAllowed(GUEST_UUID, "Mallory", "."));
        assertFalse(record.isUserAllowed(GUEST_UUID, null, "."));
    }

    @Test
    void isUserAllowedHandlesNullPrefix() {
        LockRecord record = recordWithAllowedUsers("Alice");

        assertTrue(record.isUserAllowed(GUEST_UUID, "alice", null));
    }

    @Test
    void nbtRoundTripKeepsKnownAccounts() {
        LockRecord known = recordWithAllowedUsers("Alice", "Bob").withKnownPlayer(GUEST_UUID, "Alice", ".");

        LockRecord restored = LockRecord.fromNbt(known.toNbt());

        assertEquals(known, restored);
        assertTrue(restored.isUserAllowed(GUEST_UUID, "Renamed", "."));
        assertFalse(restored.isUserAllowed(STRANGER_UUID, "Alice", "."));
        assertTrue(restored.isUserAllowed(STRANGER_UUID, "Bob", "."));
    }

    @Test
    void locksSavedWithOnlyNamesStillLetThosePlayersIn() {
        CompoundTag saved = recordWithAllowedUsers("Alice").toNbt();
        assertEquals("[{Name:\"Alice\"}]", saved.getList("AllowedUsers").orElseThrow().toString());

        assertTrue(LockRecord.fromNbt(saved).isUserAllowed(GUEST_UUID, "Alice", "."));
    }

    @Test
    void editingTheSignKeepsKnownAccountsOfNamesThatStay() {
        LockRecord known = recordWithAllowedUsers("Alice").withKnownPlayer(GUEST_UUID, "Alice", ".");

        LockRecord edited = known.withAccess(AccessMode.PRIVATE, Set.of("alice", "Bob"));

        assertEquals(Set.of("alice", "Bob"), edited.getAllowedUsers());
        assertFalse(edited.isUserAllowed(STRANGER_UUID, "Alice", "."));
    }

    @Test
    void removingAndAddingANameForgetsItsAccount() {
        LockRecord known = recordWithAllowedUsers("Alice").withKnownPlayer(GUEST_UUID, "Alice", ".");

        LockRecord reset = known.withAccess(AccessMode.PRIVATE, Set.of()).withAccess(AccessMode.PRIVATE, Set.of("Alice"));

        assertTrue(reset.isUserAllowed(STRANGER_UUID, "Alice", "."));
    }

    @Test
    void tyingAnAccountIsNotAnUpdateOfTheLock() {
        LockRecord record = sampleRecord();
        LockRecord known = record.withKnownPlayer(GUEST_UUID, "Alice", ".");

        assertNotEquals(record, known);
        assertEquals(record.getLastUpdatedAt(), known.getLastUpdatedAt());
        assertSame(known, known.withKnownPlayer(GUEST_UUID, "Alice", "."));
        assertSame(record, record.withKnownPlayer(GUEST_UUID, "Mallory", "."));
    }

    @Test
    void editingTheSignLeavesPlayersAddedByCommandAlone() {
        LockRecord record = recordWithAllowedUsers("Alice").withPlayerAdded("Carol");

        LockRecord edited = record.withAccess(AccessMode.PUBLIC, Set.of()).withAccess(AccessMode.PRIVATE, Set.of("Bob"));

        assertEquals(Set.of("Bob"), edited.getNamesOnSign());
        assertEquals(Set.of("Carol"), edited.getNamesAddedByCommand());
        assertTrue(edited.isUserAllowed(GUEST_UUID, "Carol", "."));
        assertFalse(edited.isUserAllowed(GUEST_UUID, "Alice", "."));
    }

    @Test
    void playersAddedByCommandSurviveSaving() {
        LockRecord record = recordWithAllowedUsers("Alice").withPlayerAdded("Carol").withKnownPlayer(GUEST_UUID, "Carol", ".");

        LockRecord restored = LockRecord.fromNbt(record.toNbt());

        assertEquals(record, restored);
        assertEquals(Set.of("Carol"), restored.getNamesAddedByCommand());
        assertFalse(restored.isUserAllowed(STRANGER_UUID, "Carol", "."));
    }

    @Test
    void onlyPlayersAddedByCommandCanBeRemoved() {
        LockRecord record = recordWithAllowedUsers("Alice").withPlayerAdded("Some_Player");

        assertSame(record, record.withPlayerRemoved("Alice", "."));
        assertEquals(Set.of("Alice"), record.withPlayerRemoved(".some player", ".").getAllowedUsers());
    }

    private static LockRecord recordWithAllowedUsers(String... users) {
        return new LockRecord(
            Level.OVERWORLD,
            OWNER_UUID,
            "Owner",
            BlockPos.ZERO,
            Set.of(new BlockPos(0, 64, 0)),
            AccessMode.PRIVATE,
            Set.of(users)
        );
    }
}
