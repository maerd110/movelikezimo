package com.movelikezimo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

final class SlidePlayback extends AbstractTickableSoundInstance {
    private final Player player;

    private SlidePlayback(Player player, boolean ownPlayer) {
        super((ownPlayer ? SlideSounds.SELF : SlideSounds.NEARBY).get(), SoundSource.PLAYERS, player.getRandom());
        this.player = player;
        relative = ownPlayer;
        if (ownPlayer) attenuation = Attenuation.NONE;
        else updatePosition();
    }

    static void play(Player player, boolean ownPlayer) {
        Minecraft.getInstance().getSoundManager().play(new SlidePlayback(player, ownPlayer));
    }

    @Override public boolean canPlaySound() {
        return player.isAlive() && player.level() == Minecraft.getInstance().level && SlideState.get(player).active;
    }

    @Override public void tick() {
        if (!canPlaySound()) stop();
        else if (!relative) updatePosition();
    }

    private void updatePosition() {
        x = player.getX();
        y = player.getY();
        z = player.getZ();
    }
}
