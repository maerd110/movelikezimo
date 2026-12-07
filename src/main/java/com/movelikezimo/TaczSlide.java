package com.movelikezimo;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.entity.sync.ModSyncedEntityData;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

final class TaczSlide {
    private TaczSlide() {}

    static boolean sprinting(Player player) {
        return ModList.get().isLoaded("tacz") && Bridge.sprinting(player);
    }

    static boolean canResumeSprint(Player player) {
        return !ModList.get().isLoaded("tacz") || !Bridge.aiming(player);
    }

    static boolean holdingGun(Player player) {
        return ModList.get().isLoaded("tacz") && Bridge.holdingGun(player);
    }

    static void clearSprint(Player player) {
        if (ModList.get().isLoaded("tacz")) Bridge.clearSprint(player);
    }

    private static final class Bridge {
        static boolean sprinting(Player player) {
            var operator = IGunOperator.fromLivingEntity(player);
            return operator.getSynSprintTime() > 0 && operator.getProcessedSprintStatus(true);
        }

        static boolean holdingGun(Player player) {
            return player.getMainHandItem().getItem() instanceof IGun;
        }

        static boolean aiming(Player player) {
            return IGunOperator.fromLivingEntity(player).getSynIsAiming();
        }

        static void clearSprint(Player player) {
            IGunOperator.fromLivingEntity(player).getDataHolder().sprintTimeS = 0;
            ModSyncedEntityData.SPRINT_TIME_KEY.setValue(player, 0f);
        }
    }
}
