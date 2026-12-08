package com.me.master.waitingscreen.mixin;

import com.me.master.waitingscreen.Waitingscreen;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void preventDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        if ((Object) this instanceof ServerPlayer player) {
            Waitingscreen mod = Waitingscreen.getInstance();
            if (mod.isWaitingActive() && mod.isProtectPlayers()) {
                boolean hasOp = player.hasPermissions(2);
                boolean hasBypass = mod.hasOpBypass(player.getUUID());
                boolean isExempt = mod.isPlayerExempt(player.getUUID());

                if (!(hasOp && !hasBypass) && !isExempt) {
                    cir.setReturnValue(false);
                }
            }
        }
    }
}
