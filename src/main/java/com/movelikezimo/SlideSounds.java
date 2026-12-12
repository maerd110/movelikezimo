package com.movelikezimo;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

final class SlideSounds {
    static final DeferredRegister<SoundEvent> EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MovelikeZimo.ID);
    private static final ResourceLocation SELF_ID = ResourceLocation.fromNamespaceAndPath(MovelikeZimo.ID, "slide_self");
    private static final ResourceLocation NEARBY_ID = ResourceLocation.fromNamespaceAndPath(MovelikeZimo.ID, "slide_nearby");
    static final RegistryObject<SoundEvent> SELF = EVENTS.register(SELF_ID.getPath(), () -> SoundEvent.createVariableRangeEvent(SELF_ID));
    static final RegistryObject<SoundEvent> NEARBY = EVENTS.register(NEARBY_ID.getPath(), () -> SoundEvent.createVariableRangeEvent(NEARBY_ID));

    private SlideSounds() {}
}
