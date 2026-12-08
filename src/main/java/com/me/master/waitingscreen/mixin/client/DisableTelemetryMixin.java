package com.me.master.waitingscreen.mixin.client;

import net.minecraft.client.telemetry.TelemetryEventSender;
import net.minecraft.client.telemetry.WorldSessionTelemetryManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(WorldSessionTelemetryManager.class)
public abstract class DisableTelemetryMixin {
    @ModifyVariable(
            method = "<init>(Lnet/minecraft/client/telemetry/TelemetryEventSender;ZLjava/time/Duration;Ljava/lang/String;)V",
            at = @At("HEAD"),
            argsOnly = true,
            index = 1
    )
    private static TelemetryEventSender waitingscreen$disableTelemetry(TelemetryEventSender sender) {
        return TelemetryEventSender.DISABLED;
    }
}
