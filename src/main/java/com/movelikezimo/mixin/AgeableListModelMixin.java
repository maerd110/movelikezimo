package com.movelikezimo.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.movelikezimo.SlideLegMesh;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AgeableListModel.class)
abstract class AgeableListModelMixin {
    private static final String PART_RENDER = "(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFFLnet/minecraft/client/model/geom/ModelPart;)V";

    @Inject(method = {"lambda$renderToBuffer$3" + PART_RENDER, "m_102042_" + PART_RENDER,
            "lambda$renderToBuffer$1" + PART_RENDER, "m_102062_" + PART_RENDER},
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void movelikezimo$renderLeg(PoseStack stack, VertexConsumer buffer, int light, int overlay,
                                               float r, float g, float b, float a, ModelPart part, CallbackInfo result) {
        // Select the bent meshes before other renderers can batch the original straight part.
        var leg = ((SlideLegMesh.Holder) (Object) part).movelikezimo$getLegMesh();
        if (leg == null) return;
        if (part.visible && !part.skipDraw) leg.render(stack, buffer, light, overlay, r, g, b, a);
        result.cancel();
    }
}
