package com.simpleforapanda.privatechests.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.JadeIds;
import snownee.jade.api.view.ViewGroup;
import snownee.jade.impl.BlockAccessorImpl;
import snownee.jade.impl.WailaCommonRegistration;
import snownee.jade.network.ReceiveDataPacket;
import snownee.jade.network.RequestBlockPacket;

import java.util.List;

public class JadeGameTest {
    @GameTest
    public void jadeShowsLocksAndHidesTheirItems(GameTestHelper helper) {
        OverlayScenario.check(helper, JadeGameTest::lookAt);
    }

    @GameTest
    public void jadeKeepsTheNameOfAChest(GameTestHelper helper) {
        OverlayScenario.checkCustomName(helper, JadeGameTest::lookAt);
    }

    private static OverlayScenario.Seen lookAt(ServerPlayer player, BlockHitResult hit) {
        var request = new BlockAccessorImpl.SyncData(true, hit, ItemStack.EMPTY, new CompoundTag());
        BlockAccessor accessor = request.unpack(player);
        // A client only asks for what it knows itself, so nothing of ours
        var providers = WailaCommonRegistration.instance()
            .blockDataProvidersOf(accessor.getBlockState(), accessor.getBlockEntity(), true).stream()
            .filter(provider -> !provider.getUid().getNamespace().equals("private-chests"))
            .toList();
        List<ReceiveDataPacket> answers = OverlayScenario.request(player, new RequestBlockPacket(request, providers), ReceiveDataPacket.class);
        CompoundTag answer = answers.getFirst().tag();

        String name = answer.contains(JadeIds.CORE_OBJECT_NAME.toString())
            ? accessor.decodeFromNbt(ComponentSerialization.STREAM_CODEC, answer.get(JadeIds.CORE_OBJECT_NAME.toString()))
                .map(Component::getString).orElseThrow()
            : "";
        boolean diamond = answer.contains(JadeIds.UNIVERSAL_ITEM_STORAGE.toString())
            && accessor.decodeFromNbt(ViewGroup.listCodec(ItemStack.OPTIONAL_STREAM_CODEC), answer.get(JadeIds.UNIVERSAL_ITEM_STORAGE.toString()))
                .orElseThrow().getValue().stream()
                .flatMap(group -> group.views.stream())
                .anyMatch(stack -> stack.is(Items.DIAMOND));
        return new OverlayScenario.Seen(name, diamond);
    }
}
