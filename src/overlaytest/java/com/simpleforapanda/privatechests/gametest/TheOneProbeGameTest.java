package com.simpleforapanda.privatechests.gametest;

import mcjty.theoneprobe.api.IElement;
import mcjty.theoneprobe.api.ProbeMode;
import mcjty.theoneprobe.apiimpl.elements.AbstractElementPanel;
import mcjty.theoneprobe.items.ModItems;
import mcjty.theoneprobe.network.PacketGetInfo;
import mcjty.theoneprobe.network.PacketReturnInfo;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;

import java.lang.reflect.Field;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class TheOneProbeGameTest {
    @GameTest
    public void theOneProbeShowsLocksAndHidesTheirItems(GameTestHelper helper) {
        OverlayScenario.check(helper, TheOneProbeGameTest::lookAt);
    }

    private static OverlayScenario.Seen lookAt(ServerPlayer player, BlockHitResult hit) {
        // Without a probe, The One Probe doesn't list what is in a chest
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PROBE));
        PacketGetInfo request = PacketGetInfo.create(
            player.level().dimension(), hit.getBlockPos(), ProbeMode.EXTENDED, hit, new ItemStack(Items.CHEST));
        List<PacketReturnInfo> answers = OverlayScenario.request(player, request, PacketReturnInfo.class);

        // The elements only have getters for what they draw, so read all their fields
        List<Object> contents = elementsIn(answers.getFirst().probeInfo()).flatMap(TheOneProbeGameTest::fieldsOf).toList();
        return new OverlayScenario.Seen(
            contents.stream().filter(Component.class::isInstance)
                .map(text -> ((Component) text).getString()).collect(Collectors.joining(" | ")),
            contents.stream().anyMatch(item -> item instanceof ItemStack stack && stack.is(Items.DIAMOND)));
    }

    private static Stream<IElement> elementsIn(AbstractElementPanel panel) {
        return panel.getElements().stream().flatMap(element ->
            element instanceof AbstractElementPanel child ? elementsIn(child) : Stream.of(element));
    }

    private static Stream<Object> fieldsOf(IElement element) {
        return Stream.of(element.getClass().getDeclaredFields()).map(field -> read(field, element));
    }

    private static Object read(Field field, IElement element) {
        try {
            field.setAccessible(true);
            Object value = field.get(element);
            return value == null ? "" : value;
        } catch (IllegalAccessException e) {
            throw new AssertionError(e);
        }
    }
}
