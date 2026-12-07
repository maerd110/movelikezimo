package com.movelikezimo;

import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

final class SlideSounds {
    static final DeferredRegister<SoundEvent> EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MovelikeZimo.ID);
    private static final ResourceLocation SELF_ID = ResourceLocation.fromNamespaceAndPath(MovelikeZimo.ID, "slide_self");
    private static final ResourceLocation NEARBY_ID = ResourceLocation.fromNamespaceAndPath(MovelikeZimo.ID, "slide_nearby");
    private static final RegistryObject<SoundEvent> SELF = EVENTS.register(SELF_ID.getPath(), () -> SoundEvent.createVariableRangeEvent(SELF_ID));
    private static final RegistryObject<SoundEvent> NEARBY = EVENTS.register(NEARBY_ID.getPath(), () -> SoundEvent.createVariableRangeEvent(NEARBY_ID));

    private SlideSounds() {}

    static void play(ServerPlayer player) {
        long seed = player.getRandom().nextLong();
        player.connection.send(new ClientboundSoundEntityPacket(
                SELF.getHolder().orElseThrow(), SoundSource.PLAYERS, player, 1, 1, seed));
        player.serverLevel().playSeededSound(
                player, player, NEARBY.getHolder().orElseThrow(), SoundSource.PLAYERS, 1, 1, seed);
    }
}
