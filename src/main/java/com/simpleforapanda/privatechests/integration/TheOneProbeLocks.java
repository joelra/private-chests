package com.simpleforapanda.privatechests.integration;

import com.simpleforapanda.privatechests.PrivateChests;
import mcjty.theoneprobe.api.IProbeConfig;
import mcjty.theoneprobe.api.IProbeConfigProvider;
import mcjty.theoneprobe.api.IProbeHitData;
import mcjty.theoneprobe.api.IProbeHitEntityData;
import mcjty.theoneprobe.api.IProbeInfo;
import mcjty.theoneprobe.api.IProbeInfoProvider;
import mcjty.theoneprobe.api.ITheOneProbe;
import mcjty.theoneprobe.api.ProbeMode;
import mcjty.theoneprobe.api.TheOneProbePlugin;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lock info in The One Probe, which has the server write the whole overlay.
 */
public class TheOneProbeLocks implements TheOneProbePlugin, IProbeInfoProvider, IProbeConfigProvider {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(PrivateChests.MOD_ID, "locks");

    @Override
    public void register(ITheOneProbe probe) {
        probe.registerProvider(this);
        probe.registerProbeConfigProvider(this);
    }

    @Override
    public Identifier getID() {
        return ID;
    }

    @Override
    public void addProbeInfo(ProbeMode mode, IProbeInfo info, Player player, Level level, BlockState state, IProbeHitData hit) {
        LockOverlay.find(player, level, hit.getPos()).ifPresent(lock -> info.text(
            Component.literal(lock.label()).withStyle(lock.canOpen() ? ChatFormatting.GREEN : ChatFormatting.RED)));
    }

    @Override
    public void getProbeConfig(IProbeConfig config, Player player, Level level, BlockState state, IProbeHitData hit) {
        if (LockOverlay.find(player, level, hit.getPos()).filter(lock -> !lock.canOpen()).isPresent()) {
            config.showChestContents(IProbeConfig.ConfigMode.NOT);
        }
    }

    @Override
    public void getProbeConfig(IProbeConfig config, Player player, Level level, Entity entity, IProbeHitEntityData hit) {
    }
}
