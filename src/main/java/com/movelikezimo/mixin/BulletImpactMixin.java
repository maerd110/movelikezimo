package com.movelikezimo.mixin;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntity.class)
abstract class BulletImpactMixin extends Entity {
    @Unique private static final TagKey<DamageType> movelikezimo$bullets =
            TagKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("tacz", "bullets"));

    protected BulletImpactMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Redirect(method = {"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            "m_6469_(Lnet/minecraft/world/damagesource/DamageSource;F)Z"},
            at = @At(value = "INVOKE", target = "name=/^(knockback|m_147240_)$/ desc=/^\\(DDD\\)V$/"),
            remap = false)
    private void movelikezimo$skipBulletKnockback(LivingEntity victim, double strength, double x, double z,
                                                  DamageSource source, float amount) {
        if (!movelikezimo$keepsBulletMomentum(victim, source)) victim.knockback(strength, x, z);
    }

    @Redirect(method = {"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            "m_6469_(Lnet/minecraft/world/damagesource/DamageSource;F)Z"},
            at = @At(value = "INVOKE", target = "name=/^(markHurt|m_5834_)$/ desc=/^\\(\\)V$/"),
            remap = false)
    private void movelikezimo$skipBulletMotionSync(LivingEntity victim, DamageSource source, float amount) {
        // markHurt queues a server motion packet even if no knockback was applied.
        if (!movelikezimo$keepsBulletMomentum(victim, source)) markHurt();
    }

    @Unique
    private static boolean movelikezimo$keepsBulletMomentum(Entity victim, DamageSource source) {
        return victim instanceof Player && source.is(movelikezimo$bullets);
    }
}
