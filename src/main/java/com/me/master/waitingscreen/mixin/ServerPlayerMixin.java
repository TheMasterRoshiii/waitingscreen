package com.me.master.waitingscreen.mixin;

import com.me.master.waitingscreen.util.WaitingScreenUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void waitingscreen$freezeHorizontalMovement(CallbackInfo callback) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (WaitingScreenUtil.shouldRestrictPlayer(player)) {
            Vec3 movement = player.getDeltaMovement();
            if (movement.x != 0.0D || movement.z != 0.0D) {
                player.setDeltaMovement(0.0D, movement.y, 0.0D);
            }
        }
    }
}
