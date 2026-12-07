package com.movelikezimo;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(MovelikeZimo.ID)
public final class MovelikeZimo {
    public static final String ID = "movelikezimo";

    public MovelikeZimo() {
        SlideSounds.EVENTS.register(FMLJavaModLoadingContext.get().getModEventBus());
        SlideNetwork.register();
    }
}
