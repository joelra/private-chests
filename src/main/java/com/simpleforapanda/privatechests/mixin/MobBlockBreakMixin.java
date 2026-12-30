package com.simpleforapanda.privatechests.mixin;

import com.simpleforapanda.privatechests.service.ProtectionService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin to stop mobs that smash blocks, above all the wither, from breaking protected ones.
 */
@Mixin(Level.class)
public abstract class MobBlockBreakMixin {

    @Inject(
        method = "destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z",
        at = @At("HEAD"),
        cancellable = true
    )
    private void onDestroyBlock(BlockPos pos, boolean dropItems, Entity breaker, int updateLimit, CallbackInfoReturnable<Boolean> cir) {
        if (breaker instanceof Mob && ProtectionService.isProtected((Level) (Object) this, pos)) {
            cir.setReturnValue(false);
        }
    }
}
