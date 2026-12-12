package com.movelikezimo.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.io.IOException;
import java.util.List;
import java.util.Set;

public final class SlideMixins implements IMixinConfigPlugin {
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        if (!mixin.endsWith("TaczBulletMixin") && !mixin.endsWith("TaczDebugMixin")
                && !mixin.endsWith("TaczCrawlKeyMixin") && !mixin.endsWith("SkinLayersLegMixin")
                && !mixin.endsWith("TaczLeftSupportMixin") && !mixin.endsWith("PresenceFootstepsMixin")) return true;
        try {
            var methods = MixinService.getService().getBytecodeProvider().getClassNode(target).methods;
            if (mixin.endsWith("PresenceFootstepsMixin")) return methods.stream().anyMatch(method ->
                    method.name.equals("playAttenuatedSound")
                            && method.desc.equals("(Lnet/minecraft/world/entity/LivingEntity;Ljava/lang/String;FF)V"));
            if (mixin.endsWith("SkinLayersLegMixin")) return methods.stream().anyMatch(method -> method.name.equals("renderLayers")
                    && method.desc.contains("Ldev/tr7zw/skinlayers/accessor/PlayerSettings;"));
            if (mixin.endsWith("TaczLeftSupportMixin")) return methods.stream().anyMatch(method ->
                    method.name.equals("renderFirstPersonArm") && method.desc.contains("Lnet/minecraft/world/entity/HumanoidArm;"));
            if (mixin.endsWith("TaczDebugMixin")) return methods.stream().anyMatch(method ->
                    method.name.equals("onRenderEntity") && method.desc.equals("(Lnet/minecraftforge/client/event/RenderLivingEvent$Post;)V"));
            if (mixin.endsWith("TaczCrawlKeyMixin")) return methods.stream().anyMatch(method ->
                    method.name.equals("onCrawlPress") && method.desc.equals("(Lnet/minecraftforge/client/event/InputEvent$Key;)V"));
            return methods.stream().anyMatch(method -> method.name.equals("getHitResult")
                    && method.desc.endsWith(")Lcom/tacz/guns/entity/EntityKineticBullet$EntityResult;"));
        } catch (ClassNotFoundException | IOException ignored) {
            return false;
        }
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> own, Set<String> other) {}
    @Override public List<String> getMixins() { return List.of(); }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
