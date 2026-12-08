package com.me.master.waitingscreen.mixin;

import com.me.master.waitingscreen.Waitingscreen;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
public abstract class ExceptionHandlerMixin {
    @Inject(method = "exceptionCaught", at = @At("HEAD"))
    private void waitingscreen$logNetworkFailure(
            ChannelHandlerContext context, Throwable throwable, CallbackInfo callback) {
        Waitingscreen mod = Waitingscreen.getInstance();
        if (mod.isWaitingActive()) {
            Waitingscreen.LOGGER.error("Network exception during the waiting period", throwable);
        }
    }
}
