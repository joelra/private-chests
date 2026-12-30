package com.simpleforapanda.privatechests.gametest;

import com.mojang.brigadier.suggestion.Suggestion;
import com.simpleforapanda.privatechests.model.AccessMode;
import com.simpleforapanda.privatechests.model.LockRecord;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundCommandSuggestionsPacket;
import net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.simpleforapanda.privatechests.gametest.CommandGameTest.run;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.ABSENT_OWNER;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.channelOf;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.chatSentTo;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.editSign;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.lockAt;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.lockDirectly;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.placeSign;

/**
 * In-world tests for {@code /lock add} and {@code /lock remove}. The players they add are
 * not online, since mock players all have the same name.
 */
public class PlayerAccessGameTest {
    private static final BlockPos CHEST = new BlockPos(2, 1, 3);
    private static final BlockPos SIGN = CHEST.north();

    @GameTest
    public void addedPlayersCanOpenWithoutBeingOnTheSign(GameTestHelper helper) {
        ServerPlayer owner = lockChest(helper, "[private]", "Alice");
        lookAt(helper, owner, CHEST);

        expect(helper, "Added Bob Smith. They can now open this container. They are not online, so check that the name is spelled right.",
            run(helper, owner, "lock add Bob Smith"));
        expect(helper, "Bob Smith already has access.", run(helper, owner, "lock add Bob Smith"));
        expect(helper, "Alice already has access.", run(helper, owner, "lock add Alice"));
        expectAccess(helper, Set.of("Alice"), Set.of("Bob Smith"));
        if (!lock(helper).isUserAllowed(UUID.randomUUID(), "Bob Smith", ".")) {
            helper.fail("An added player must have access");
        }

        String info = run(helper, owner, "lock info " + coordinates(helper));
        if (!info.contains("Allowed Users: Alice, Bob Smith (added by command)")) {
            helper.fail("Unexpected /lock info output: " + info);
        }

        // Looking at the sign works too
        lookAt(helper, owner, SIGN);
        expect(helper, "Removed bob smith.", run(helper, owner, "lock remove bob smith"));
        expect(helper, "Alice is on the sign. Edit the sign to remove them.", run(helper, owner, "lock remove Alice"));
        expect(helper, "Carol was not added to this container.", run(helper, owner, "lock remove Carol"));
        expectAccess(helper, Set.of("Alice"), Set.of());
        helper.succeed();
    }

    @GameTest
    public void signEditsKeepAddedPlayers(GameTestHelper helper) {
        ServerPlayer owner = lockChest(helper, "[private]", "Alice");
        lookAt(helper, owner, CHEST);
        run(helper, owner, "lock add Dave");

        editSign(helper, SIGN, owner, "[private]", "Alice", "Bob", "Carol");
        expectChat(helper, owner, "Lock updated. 4 player(s) now have access. Sign full? Use /lock add <player> to add more players.");
        expectAccess(helper, Set.of("Alice", "Bob", "Carol"), Set.of("Dave"));

        editSign(helper, SIGN, owner, "[public]");
        editSign(helper, SIGN, owner, "[private]", "Bob");
        expectChat(helper, owner, "Lock updated. 2 player(s) now have access.");
        expectAccess(helper, Set.of("Bob"), Set.of("Dave"));

        editSign(helper, SIGN, owner, "");
        expectChat(helper, owner, "Protection removed from container. These players added with /lock add lost their access: Dave.");
        helper.succeed();
    }

    @GameTest
    public void onlyTheOwnerCanAddPlayers(GameTestHelper helper) {
        helper.setBlock(CHEST, Blocks.CHEST);
        LockRecord lock = lockDirectly(helper, CHEST, ABSENT_OWNER, "Alex");
        ServerPlayer stranger = helper.makeMockServerPlayerInLevel();
        lookAt(helper, stranger, CHEST);

        expect(helper, "You do not own this lock.", run(helper, stranger, "lock add Mallory"));
        expect(helper, "You do not own this lock.", run(helper, stranger, "lock remove Mallory"));
        if (!lock(helper).equals(lock)) {
            helper.fail("A stranger must not change who has access");
        }
        helper.succeed();
    }

    @GameTest
    public void addNeedsALockInSight(GameTestHelper helper) {
        ServerPlayer owner = lockChest(helper, "[private]");
        lookAt(helper, owner, CHEST);
        owner.lookAt(EntityAnchorArgument.Anchor.EYES, owner.getEyePosition().add(0, 5, 0));

        expect(helper, "Look at a locked chest or barrel, or its sign, and try again.", run(helper, owner, "lock add Bob"));
        expectAccess(helper, Set.of(), Set.of());
        helper.succeed();
    }

    @GameTest
    public void removeSuggestsAddedPlayersToTheOwnerOnly(GameTestHelper helper) {
        ServerPlayer owner = lockChest(helper, "[private]", "Alice");
        ServerPlayer stranger = helper.makeMockServerPlayerInLevel();
        lookAt(helper, owner, CHEST);
        lookAt(helper, stranger, CHEST);
        run(helper, owner, "lock add Bob Smith");

        if (!suggestions(owner, "lock remove b").equals(List.of("Bob Smith"))) {
            helper.fail("The owner should be offered the added player: " + suggestions(owner, "lock remove b"));
        }
        if (!suggestions(stranger, "lock remove ").isEmpty()) {
            helper.fail("Suggestions must not tell strangers who has access");
        }
        helper.succeed();
    }

    private static ServerPlayer lockChest(GameTestHelper helper, String... signLines) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.setBlock(CHEST, Blocks.CHEST);
        placeSign(helper, SIGN, Direction.NORTH);
        editSign(helper, SIGN, owner, signLines);
        expectChat(helper, owner, "Container is now protected. To add more players, look at it and use /lock add <player>.");
        return owner;
    }

    /** From two blocks away, on the side where nothing is in between. */
    private static void lookAt(GameTestHelper helper, ServerPlayer player, BlockPos target) {
        BlockPos standAt = target.equals(SIGN) ? target.north(2) : target.south(2);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(standAt)));
        // A wall sign hangs at the back of its block
        Vec3 point = Vec3.atCenterOf(helper.absolutePos(target)).add(0, 0, target.equals(SIGN) ? 0.45 : 0);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, point);
    }

    /** What the server offers when the player has typed this much, as asked for by a real client. */
    private static List<String> suggestions(ServerPlayer player, String typed) {
        player.connection.handleCustomCommandSuggestions(new ServerboundCommandSuggestionPacket(0, "/" + typed));
        // From 26.3 on, the answer may have to wait for a tick
        for (int i = 0; i < 20; i++) {
            player.connection.tick();
        }
        return channelOf(player).outboundMessages().stream()
            .filter(ClientboundCommandSuggestionsPacket.class::isInstance)
            .map(packet -> ((ClientboundCommandSuggestionsPacket) packet).toSuggestions())
            .toList().getLast().getList().stream().map(Suggestion::getText).toList();
    }

    private static String coordinates(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(CHEST);
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static LockRecord lock(GameTestHelper helper) {
        return lockAt(helper, CHEST).orElseThrow();
    }

    private static void expectAccess(GameTestHelper helper, Set<String> onSign, Set<String> added) {
        LockRecord lock = lock(helper);
        if (lock.getAccessMode() != AccessMode.PRIVATE || !lock.getNamesOnSign().equals(onSign) || !lock.getNamesAddedByCommand().equals(added)) {
            helper.fail("Expected " + onSign + " on the sign and " + added + " added, but was: " + lock);
        }
    }

    private static void expect(GameTestHelper helper, String expected, String actual) {
        if (!actual.equals(expected)) {
            helper.fail("Expected \"" + expected + "\", but was \"" + actual + "\"");
        }
    }

    private static void expectChat(GameTestHelper helper, ServerPlayer player, String expected) {
        List<String> chat = chatSentTo(player);
        expect(helper, expected, chat.isEmpty() ? "" : chat.getLast());
    }
}
