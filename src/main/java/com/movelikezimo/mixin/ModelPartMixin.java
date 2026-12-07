package com.movelikezimo.mixin;

import com.movelikezimo.SlideLegMesh;
import com.movelikezimo.SlideDebug;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = ModelPart.class, priority = 900)
abstract class ModelPartMixin implements SlideLegMesh.Holder {
    @Unique private SlideLegMesh movelikezimo$legMesh;

    @Inject(method = {"translateAndRotate(Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            "m_104299_(Lcom/mojang/blaze3d/vertex/PoseStack;)V"},
            at = @At("RETURN"), remap = false)
    private void movelikezimo$sampleRenderedPart(PoseStack pose, CallbackInfo callback) {
        // Both the standard renderer and Accelerated Rendering apply this transform.
        SlideDebug.transformedPart((ModelPart) (Object) this, pose.last());
    }

    @Override public void movelikezimo$setLegMesh(SlideLegMesh mesh) {
        movelikezimo$legMesh = mesh;
    }

    @Override public SlideLegMesh movelikezimo$getLegMesh() {
        return movelikezimo$legMesh;
    }
}
