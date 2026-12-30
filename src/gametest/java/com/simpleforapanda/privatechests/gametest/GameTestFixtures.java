package com.simpleforapanda.privatechests.gametest;

import io.netty.channel.embedded.EmbeddedChannel;
import com.simpleforapanda.privatechests.model.LockRecord;
import com.simpleforapanda.privatechests.service.AccessControlService;
import com.simpleforapanda.privatechests.state.LockState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.FilteredText;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;

import java.util.ArrayList;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Shared setup helpers for the protection game tests.
 */
final class GameTestFixtures {

    static final UUID ABSENT_OWNER = UUID.fromString("11111111-2222-3333-4444-555555555555");

    private GameTestFixtures() {
    }

    static LockState lockState(GameTestHelper helper) {
        return LockState.get(helper.getLevel().getServer());
    }

    static Optional<LockRecord> lockAt(GameTestHelper helper, BlockPos containerRel) {
        return lockState(helper).getLock(helper.getLevel(), helper.absolutePos(containerRel));
    }

    /**
     * Edits the sign through the real updateSignText path, so the SignEditMixin
     * and SignEditService run exactly as they would for a player packet.
     */
    static void editSign(GameTestHelper helper, BlockPos signRel, ServerPlayer editor, String... lines) {
        helper.getBlockEntity(signRel, SignBlockEntity.class).setAllowedPlayerEditor(editor.getUUID());
        editSignWithoutPermission(helper, signRel, editor, lines);
    }

    /** Sends sign text the way a modified client could: without having opened the sign. */
    static void editSignWithoutPermission(GameTestHelper helper, BlockPos signRel, ServerPlayer editor, String... lines) {
        List<FilteredText> text = new ArrayList<>(4);
        for (int i = 0; i < 4; i++) {
            text.add(FilteredText.passThrough(i < lines.length ? lines[i] : ""));
        }

        SignBlockEntity sign = helper.getBlockEntity(signRel, SignBlockEntity.class);
        //? if >=26.3 {
        sign.updateSignText(editor, net.minecraft.world.level.block.entity.SignTextSlot.FRONT, text);
        //?} else {
        /*sign.updateSignText(editor, true, text);
        *///?}
    }

    static void placeSign(GameTestHelper helper, BlockPos signRel, Direction facing) {
        helper.setBlock(signRel, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing));
    }

    /** Whether a player with no rights to the container could open it. */
    static boolean strangerCanOpen(GameTestHelper helper, BlockPos containerRel) {
        ServerPlayer stranger = helper.makeMockServerPlayerInLevel();
        return AccessControlService.canAccess(stranger, helper.getLevel(), helper.absolutePos(containerRel)).allowed();
    }

    /**
     * Locks the container for a player who is not around, with a real sign on its
     * north side, since locks without a sign are discarded as soon as they are used.
     */
    static LockRecord lockDirectly(GameTestHelper helper, BlockPos containerRel, UUID ownerUuid, String ownerName) {
        placeSign(helper, containerRel.north(), Direction.NORTH);
        editSign(helper, containerRel.north(), helper.makeMockServerPlayerInLevel(), "[private]");
        LockRecord created = lockAt(helper, containerRel).orElseThrow();
        LockRecord record = created.withOwner(ownerUuid, ownerName);
        lockState(helper).replaceLock(created, record);
        return record;
    }

    /** Every chat message sent to a mock player so far. */
    static List<String> chatSentTo(ServerPlayer mockPlayer) {
        return channelOf(mockPlayer).outboundMessages().stream()
            .filter(ClientboundSystemChatPacket.class::isInstance)
            .map(packet -> ((ClientboundSystemChatPacket) packet).content().getString())
            .toList();
    }

    /** Where everything the server sends to a mock player ends up. */
    static EmbeddedChannel channelOf(ServerPlayer mockPlayer) {
        try {
            Field connection = ServerCommonPacketListenerImpl.class.getDeclaredField("connection");
            connection.setAccessible(true);
            Field channel = Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            return (EmbeddedChannel) channel.get(connection.get(mockPlayer.connection));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
