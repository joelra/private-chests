package com.simpleforapanda.privatechests.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simpleforapanda.privatechests.service.ProtectionService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Mixin to stop the ender dragon from flying through protected blocks. It removes
 * blocks directly rather than breaking them, so {@link MobBlockBreakMixin} misses it.
 */
@Mixin(EnderDragon.class)
public abstract class EnderDragonMixin {

    @WrapOperation(
        method = "checkWalls",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z")
    )
    private boolean onRemoveBlock(ServerLevel level, BlockPos pos, boolean movedByPiston, Operation<Boolean> original) {
        return !ProtectionService.isProtected(level, pos) && original.call(level, pos, movedByPiston);
    }
}
