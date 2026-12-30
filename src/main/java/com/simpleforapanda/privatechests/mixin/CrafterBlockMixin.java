package com.simpleforapanda.privatechests.mixin;

import com.simpleforapanda.privatechests.service.ProtectionService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to block crafters from crafting into locked containers,
 * when {@code blockGolemsAndCrafters} is on.
 */
@Mixin(CrafterBlock.class)
public abstract class CrafterBlockMixin {

    /**
     * Cancel before anything is crafted, so the crafter keeps its ingredients.
     */
    @Inject(method = "dispenseFrom", at = @At("HEAD"), cancellable = true)
    private void onDispenseFrom(BlockState state, ServerLevel level, BlockPos pos, CallbackInfo ci) {
        BlockPos targetPos = pos.relative(state.getValue(BlockStateProperties.ORIENTATION).front());
        if (ProtectionService.isGolemOrCrafterBlocked(level, targetPos)) {
            ci.cancel();
        }
    }
}
