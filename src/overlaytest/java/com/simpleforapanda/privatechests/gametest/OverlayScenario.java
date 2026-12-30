package com.simpleforapanda.privatechests.gametest;

import io.netty.channel.embedded.EmbeddedChannel;
import com.simpleforapanda.privatechests.model.AccessMode;
import com.simpleforapanda.privatechests.model.LockRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.ABSENT_OWNER;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.lockDirectly;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.lockState;

/**
 * What every overlay mod must and must not show, checked on the server's real answer
 * to the request that the mod's client sends when a player looks at a block.
 */
final class OverlayScenario {
    private static final BlockPos CHEST = new BlockPos(2, 1, 2);

    /** Everything the answer says: its texts joined together, and whether the diamond in the chest is in it. */
    record Seen(String text, boolean diamond) {
    }

    @FunctionalInterface
    interface Overlay {
        Seen lookAt(ServerPlayer player, BlockHitResult hit);
    }

    private OverlayScenario() {
    }

    static void check(GameTestHelper helper, Overlay overlay) {
        helper.setBlock(CHEST, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(CHEST, ChestBlockEntity.class);
        chest.setItem(0, new ItemStack(Items.DIAMOND));

        Seen unlocked = look(helper, overlay, player(helper));
        expect(helper, "an unlocked chest", unlocked, null, true);
        if (unlocked.text().contains("ocked by")) {
            helper.fail("An unlocked chest must not be shown as locked: " + unlocked);
        }

        LockRecord lock = lockDirectly(helper, CHEST, ABSENT_OWNER, "Alex");
        expect(helper, "someone else's chest", look(helper, overlay, player(helper)), "Locked by Alex", false);

        ServerPlayer owner = player(helper);
        LockRecord owned = lock.withOwner(owner.getUUID(), "Owner");
        lockState(helper).replaceLock(lock, owned);
        expect(helper, "their own chest", look(helper, overlay, owner), "Locked by you", true);

        ServerPlayer guest = player(helper);
        LockRecord shared = lock.withAccess(AccessMode.PRIVATE, Set.of(guest.getName().getString()));
        lockState(helper).replaceLock(owned, shared);
        expect(helper, "a shared chest", look(helper, overlay, guest), "Locked by Alex, shared with you", true);
        if (!lockState(helper).getLock(helper.getLevel(), helper.absolutePos(CHEST)).orElseThrow().equals(shared)) {
            helper.fail("Looking at a chest must not tie the listed name to the player");
        }

        lockState(helper).replaceLock(shared, lock.withAccess(AccessMode.PUBLIC, Set.of()));
        expect(helper, "a public chest", look(helper, overlay, player(helper)), "Public, owned by Alex", true);
        helper.succeed();
    }

    /** For the mods that show the name a player gave a chest: the lock must not replace it. */
    static void checkCustomName(GameTestHelper helper, Overlay overlay) {
        helper.setBlock(CHEST, Blocks.CHEST);
        ItemStack renamed = new ItemStack(Items.CHEST);
        renamed.set(DataComponents.CUSTOM_NAME, Component.literal("Loot"));
        helper.getBlockEntity(CHEST, ChestBlockEntity.class).applyComponentsFromItemStack(renamed);
        lockDirectly(helper, CHEST, ABSENT_OWNER, "Alex");

        Seen seen = look(helper, overlay, player(helper));
        expect(helper, "a named chest", seen, "Loot", false);
        expect(helper, "a named chest", seen, "Locked by Alex", false);
        helper.succeed();
    }

    /** A new player next to the chest, as the overlay mods ignore requests from far away. */
    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(Vec3.atCenterOf(helper.absolutePos(CHEST.south(2))));
        return player;
    }

    private static Seen look(GameTestHelper helper, Overlay overlay, ServerPlayer player) {
        BlockPos pos = helper.absolutePos(CHEST);
        return overlay.lookAt(player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
    }

    private static void expect(GameTestHelper helper, String what, Seen seen, String text, boolean diamond) {
        if (text != null && !seen.text().contains(text)) {
            helper.fail("Looking at " + what + " should show \"" + text + "\", but was: " + seen);
        }
        if (seen.diamond() != diamond) {
            helper.fail("Looking at " + what + " should " + (diamond ? "" : "not ") + "show what is inside, but was: " + seen);
        }
    }

    /** Sends the request the way a client does, and returns the server's answers of one type. */
    static <T> List<T> request(ServerPlayer player, CustomPacketPayload request, Class<T> answerType) {
        EmbeddedChannel channel = GameTestFixtures.channelOf(player);
        channel.outboundMessages().clear();
        new ServerboundCustomPayloadPacket(request).handle(player.connection);
        return channel.outboundMessages().stream()
            .filter(ClientboundCustomPayloadPacket.class::isInstance)
            .map(packet -> ((ClientboundCustomPayloadPacket) packet).payload())
            .filter(answerType::isInstance)
            .map(answerType::cast)
            .toList();
    }
}
