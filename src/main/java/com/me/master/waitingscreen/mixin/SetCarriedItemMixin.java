package com.me.master.waitingscreen.mixin;

import com.me.master.waitingscreen.util.WaitingScreenUtil;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class SetCarriedItemMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handleSetCarriedItem", at = @At("HEAD"), cancellable = true)
    private void waitingscreen$blockSlotChange(ServerboundSetCarriedItemPacket packet, CallbackInfo callback) {
        if (WaitingScreenUtil.isOnServerThread(player) && WaitingScreenUtil.shouldBlockPlayerAction(player)) {
            player.connection.send(new ClientboundSetCarriedItemPacket(player.getInventory().selected));
            callback.cancel();
        }
    }
}
