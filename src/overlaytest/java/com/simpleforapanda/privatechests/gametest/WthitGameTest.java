package com.simpleforapanda.privatechests.gametest;

import mcp.mobius.waila.network.play.c2s.BlockDataRequestPlayC2SPacket;
import mcp.mobius.waila.network.play.s2c.RawDataResponsePlayS2CPacket;
import mcp.mobius.waila.network.play.s2c.TypedDataResponsePlayS2CPacket;
import mcp.mobius.waila.plugin.extra.data.ItemDataImpl;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

public class WthitGameTest {
    @GameTest
    public void wthitShowsLocksAndHidesTheirItems(GameTestHelper helper) {
        OverlayScenario.check(helper, WthitGameTest::lookAt);
    }

    @GameTest
    public void wthitKeepsTheNameOfAChest(GameTestHelper helper) {
        OverlayScenario.checkCustomName(helper, WthitGameTest::lookAt);
    }

    private static OverlayScenario.Seen lookAt(ServerPlayer player, BlockHitResult hit) {
        String name = "";
        boolean diamond = false;
        List<CustomPacketPayload> answers = OverlayScenario.request(
            player, new BlockDataRequestPlayC2SPacket.Payload(hit), CustomPacketPayload.class);
        for (CustomPacketPayload answer : answers) {
            if (answer instanceof RawDataResponsePlayS2CPacket.Payload raw) {
                name = raw.data().getString("customName").orElse("");
            } else if (answer instanceof TypedDataResponsePlayS2CPacket.Payload typed && typed.data() instanceof ItemDataImpl items) {
                diamond |= items.items().stream().anyMatch(stack -> stack.is(Items.DIAMOND));
            }
        }
        return new OverlayScenario.Seen(name, diamond);
    }
}
