package com.me.master.waitingscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.me.master.waitingscreen.Waitingscreen;
import com.me.master.waitingscreen.util.WaitingScreenUtil;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerEntityMixin {

    @WrapMethod(method = "damage")
    private boolean waitingscreen$preventDamage(DamageSource source, float amount, Operation<Boolean> original) {
        ServerPlayerEntity self = (ServerPlayerEntity) (Object) this;
        if (Waitingscreen.getInstance().isProtectPlayers()
                && !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && WaitingScreenUtil.shouldRestrictPlayer(self)) {
            return false;
        }
        return original.call(source, amount);
    }
}
