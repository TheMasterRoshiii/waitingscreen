package com.me.master.waitingscreen.mixin;

import com.me.master.waitingscreen.util.WaitingScreenUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void waitingscreen$limitMovement(CallbackInfo callback) {
        if ((Object) this instanceof ServerPlayer player && WaitingScreenUtil.shouldRestrictPlayer(player)) {
            Vec3 movement = player.getDeltaMovement();
            player.setDeltaMovement(0.0D, Math.max(movement.y, -0.1D), 0.0D);
        }
    }
}
