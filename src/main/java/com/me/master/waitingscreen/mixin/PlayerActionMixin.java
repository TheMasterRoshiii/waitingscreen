package com.me.master.waitingscreen.mixin;

import com.me.master.waitingscreen.util.WaitingScreenUtil;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PlayerActionMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void waitingscreen$blockItemDrop(ServerboundPlayerActionPacket packet, CallbackInfo callback) {
        if (!WaitingScreenUtil.isOnServerThread(player) || !WaitingScreenUtil.shouldBlockPlayerAction(player)) {
            return;
        }
        ServerboundPlayerActionPacket.Action action = packet.getAction();
        if (action == ServerboundPlayerActionPacket.Action.DROP_ITEM ||
                action == ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS ||
                action == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND) {
            player.containerMenu.sendAllDataToRemote();
            callback.cancel();
        }
    }
}
