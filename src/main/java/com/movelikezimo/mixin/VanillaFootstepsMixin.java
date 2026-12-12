package com.movelikezimo.mixin;

import com.movelikezimo.SlideState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class VanillaFootstepsMixin {
    @Inject(method = {"walkingStepSound(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
            "m_280440_(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"},
            at = @At("HEAD"), cancellable = true, remap = false)
    private void movelikezimo$muteProneFootsteps(BlockPos pos, BlockState block, CallbackInfo callback) {
        if (SlideState.mutesFootsteps((Entity) (Object) this)) callback.cancel();
    }
}
