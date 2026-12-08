package com.me.master.waitingscreen.mixin;

import com.me.master.waitingscreen.Waitingscreen;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
public abstract class PacketValidationMixin {
    @Inject(
            method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void waitingscreen$validatePacket(ChannelHandlerContext context, Packet<?> packet, CallbackInfo callback) {
        if (!context.channel().isActive()) {
            Waitingscreen.LOGGER.warn("Discarding a packet from an inactive channel");
            callback.cancel();
        }
    }
}
