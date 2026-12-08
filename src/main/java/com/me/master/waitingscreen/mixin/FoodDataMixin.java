package com.me.master.waitingscreen.mixin;

import com.me.master.waitingscreen.Waitingscreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FoodData.class)
public class FoodDataMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void freezeHunger(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer) {
            Waitingscreen mod = Waitingscreen.getInstance();
            if (mod.isWaitingActive() && mod.isFreezeHunger()) {
                boolean hasOp = serverPlayer.hasPermissions(2);
                boolean hasBypass = mod.hasOpBypass(serverPlayer.getUUID());
                boolean isExempt = mod.isPlayerExempt(serverPlayer.getUUID());

                if (!(hasOp && !hasBypass) && !isExempt) {
                    ci.cancel();
                }
            }
        }
    }
}
